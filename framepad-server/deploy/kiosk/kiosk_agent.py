#!/usr/bin/env python3
"""Lightweight FramePad Kiosk hardware reporter & remote display config agent."""
from __future__ import annotations
import json
import os
import platform
import re
import subprocess
import time
import urllib.request

SERVER_BASE = os.environ.get("FRAMEPAD_SERVER_BASE", "http://10.1.1.31:61209").rstrip("/")
CLIENT_ID = os.environ.get("FRAMEPAD_CLIENT_ID", "onecloud-1").strip()
AGENT_VERSION = "0.5.19"
XORG_CONF = "/etc/X11/xorg.conf.d/20-framepad-display.conf"
ENV_FILE = "/etc/framepad-kiosk.env"
START_SH = "/opt/framepad-kiosk/start-kiosk.sh"
STATE_FILE = "/tmp/framepad-kiosk-agent.state"


def _run(cmd: list[str], timeout: int = 5, env: dict | None = None) -> str:
    try:
        p = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout, env=env)
        return p.stdout if p.returncode == 0 else ""
    except Exception:
        return ""


def _ratio_label(w: int, h: int) -> str:
    if not (w and h):
        return ""
    r = w / float(h)
    for label, target in (("16:10", 1.6), ("16:9", 16 / 9), ("3:2", 1.5), ("4:3", 4 / 3), ("5:4", 1.25)):
        if abs(r - target) < 0.035:
            return label
    return f"{r:.2f}:1"


def read_edid() -> tuple[str, str]:
    for path in (
        "/sys/class/drm/card1-HDMI-A-1/edid",
        "/sys/class/drm/card0-HDMI-A-1/edid",
    ):
        if not os.path.isfile(path):
            continue
        try:
            d = open(path, "rb").read()
            if len(d) >= 128:
                b = d[54:72]
                if b[0] or b[1]:
                    ha = b[2] | ((b[4] & 0xF0) << 4)
                    va = b[5] | ((b[7] & 0xF0) << 4)
                    return f"{ha}x{va}", _ratio_label(ha, va)
        except Exception:
            pass
    return "", ""


def read_xrandr() -> dict:
    env = {**os.environ, "DISPLAY": ":0", "XAUTHORITY": "/root/.Xauthority"}
    out = _run(["xrandr"], env=env)
    info = {"current_mode": "", "current_rate": None, "physical_mm": "", "modes": []}
    for line in out.splitlines():
        if " connected " in line:
            m_mm = re.search(r"(\d+mm x \d+mm)", line)
            if m_mm and m_mm.group(1) != "0mm x 0mm":
                info["physical_mm"] = m_mm.group(1)
            m_cur = re.search(r"(\d{3,4}x\d{3,4})\+\d+\+\d+", line)
            if m_cur and not info["current_mode"]:
                info["current_mode"] = m_cur.group(1)
            continue
        m_mode = re.match(r"^\s+(\d+x\d+)\s+(.+)$", line)
        if not m_mode:
            continue
        res = m_mode.group(1)
        rest = m_mode.group(2)
        rates = []
        for tok in rest.split():
            m_r = re.match(r"^(\d+(?:\.\d+)?)([*+]*)$", tok)
            if not m_r:
                continue
            rv = round(float(m_r.group(1)), 2)
            rates.append(rv)
            if "*" in m_r.group(2):
                info["current_mode"] = res
                info["current_rate"] = rv
        if rates:
            info["modes"].append({"mode": res, "rates": sorted(set(rates), reverse=True)[:4]})

    # Also merge DRM modes so EDID-supported modes appear even if Xorg only lists fallbacks
    seen = {m["mode"] for m in info["modes"]}
    drm_modes = "/sys/class/drm/card1-HDMI-A-1/modes"
    if os.path.isfile(drm_modes):
        try:
            for raw in open(drm_modes, encoding="utf-8"):
                m_str = raw.strip()
                if re.match(r"^\d{3,4}x\d{3,4}$", m_str) and m_str not in seen:
                    seen.add(m_str)
                    info["modes"].append({"mode": m_str, "rates": [60.0]})
        except Exception:
            pass
    if info["current_mode"] and info["current_mode"] not in seen:
        info["modes"].append({"mode": info["current_mode"], "rates": [info["current_rate"] or 60.0]})
    return info


def read_clocks() -> tuple[float | None, float | None, bool | None]:
    p = "/sys/kernel/debug/clk/clk_summary"
    if not os.path.isfile(p):
        return None, None, None
    try:
        txt = open(p, "r", encoding="utf-8", errors="ignore").read()
        mh = re.search(r"hdmi_pll_hdmi_out\s+\d+\s+\d+\s+\d+\s+(\d+)", txt)
        mv = re.search(r"vid_pll_final_div\s+\d+\s+\d+\s+\d+\s+(\d+)", txt)
        hdmi_mhz = round(int(mh.group(1)) / 1e7, 3) if mh else None
        vid_mhz = round(int(mv.group(1)) / 1e6, 3) if mv else None
        locked = None
        if hdmi_mhz is not None and vid_mhz is not None:
            locked = (abs(hdmi_mhz - vid_mhz) < 0.05) or (abs(hdmi_mhz * 2 - vid_mhz) < 0.05)
        return hdmi_mhz, vid_mhz, locked
    except Exception:
        return None, None, None


def read_mem_temp() -> dict:
    out = {}
    try:
        mem = {}
        for line in open("/proc/meminfo", encoding="utf-8"):
            parts = line.split()
            if len(parts) >= 2:
                mem[parts[0].rstrip(":")] = int(parts[1])
        tot = mem.get("MemTotal", 0) // 1024
        avail = mem.get("MemAvailable", 0) // 1024
        out["mem_total_mb"] = tot
        out["mem_used_mb"] = max(0, tot - avail)
    except Exception:
        pass
    try:
        t_raw = int(open("/sys/class/thermal/thermal_zone0/temp").read().strip())
        out["temp_c"] = round(t_raw / 1000.0, 1)
    except Exception:
        pass
    return out


def read_soc() -> str:
    try:
        m = open("/proc/device-tree/model", "rb").read().decode("utf-8", "ignore").replace("\x00", "").strip()
        if m:
            return m
    except Exception:
        pass
    return "Amlogic S805"


def post_json(url: str, obj: dict, timeout: float = 6.0) -> dict | None:
    data = json.dumps(obj, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return json.loads(r.read().decode("utf-8"))


def get_json(url: str, timeout: float = 5.0) -> dict | None:
    with urllib.request.urlopen(url, timeout=timeout) as r:
        return json.loads(r.read().decode("utf-8"))


def load_last_version() -> int:
    try:
        return int(open(STATE_FILE).read().strip())
    except Exception:
        return -1


def save_last_version(v: int) -> None:
    try:
        with open(STATE_FILE, "w") as f:
            f.write(str(v))
    except Exception:
        pass


def apply_desired(cfg_view: dict, avail_modes: set[str]) -> None:
    des = cfg_view.get("desired") or {}
    res = str(des.get("resolution") or "1280x720")
    if avail_modes and res not in avail_modes:
        print(f"[agent] requested mode {res} not in xrandr modes, skip", flush=True)
        return
    use_gpu = bool(des.get("use_gpu", True))
    url_path = str(cfg_view.get("recommended_url_path") or f"/lite/?client={CLIENT_ID}")
    full_url = SERVER_BASE + url_path
    m_wh = re.match(r"^(\d+)x(\d+)$", res)
    w, h = (int(m_wh.group(1)), int(m_wh.group(2))) if m_wh else (1280, 720)

    accel_block = '    Option "AccelMethod" "glamor"' if use_gpu else '    Option "AccelMethod" "none"\n    Option "ShadowFB" "true"'
    xorg_txt = f"""Section "Device"
    Identifier "MesonDRM"
    Driver "modesetting"
    Option "kmsdev" "/dev/dri/card1"
{accel_block}
EndSection

Section "Monitor"
    Identifier "HDMI-1"
    Option "PreferredMode" "{res}"
EndSection
"""
    open(XORG_CONF, "w", encoding="utf-8").write(xorg_txt)

    env_txt = f"""FRAMEPAD_DISPLAY_URL="{full_url}"
KIOSK_BROWSER="chromium"
KIOSK_RESOLUTION="{res}"
KIOSK_USE_GPU="{'1' if use_gpu else '0'}"
KIOSK_EXTRA_FLAGS=""
"""
    open(ENV_FILE, "w", encoding="utf-8").write(env_txt)

    if os.path.isfile(START_SH):
        txt = open(START_SH, "r", encoding="utf-8").read()
        new_txt = re.sub(
            r"# Explicitly select clean.*?fi",
            f"""# Explicitly select clean {res} mode
if command -v xrandr >/dev/null 2>&1; then
  xrandr --output HDMI-1 --mode {res} --rate 60 >/dev/null 2>&1 || \\
  xrandr --output HDMI-1 --mode {res} >/dev/null 2>&1 || true
fi""",
            txt,
            flags=re.S,
        )
        new_txt = re.sub(r"--window-size=\d+,\d+", f"--window-size={w},{h}", new_txt)
        tmp_sh = START_SH + ".tmp"
        with open(tmp_sh, "w", encoding="utf-8") as f:
            f.write(new_txt)
        os.chmod(tmp_sh, 0o755)
        os.replace(tmp_sh, START_SH)

    print(f"[agent] applying v{des.get('version')}: {res}, gpu={use_gpu}, url={full_url}", flush=True)
    subprocess.run(["systemctl", "restart", "framepad-kiosk.service"], timeout=20)


def build_report() -> dict:
    edid_native, panel_ratio = read_edid()
    xr = read_xrandr()
    hdmi_mhz, vid_mhz, locked = read_clocks()
    mt = read_mem_temp()
    return {
        "client": CLIENT_ID,
        "edid_native": edid_native,
        "panel_ratio": panel_ratio,
        "physical_mm": xr["physical_mm"],
        "current_mode": xr["current_mode"],
        "current_rate": xr["current_rate"],
        "hdmi_clock_mhz": hdmi_mhz,
        "vid_clock_mhz": vid_mhz,
        "pll_locked": locked,
        "modes": xr["modes"],
        "soc": read_soc(),
        "arch": platform.machine(),
        "kernel": platform.release(),
        "agent_version": AGENT_VERSION,
        **mt,
    }


def _set_screen_power(on: bool) -> None:
    env = {**os.environ, "DISPLAY": ":0", "XAUTHORITY": "/root/.Xauthority"}
    state = "on" if on else "off"
    subprocess.run(["xset", "dpms", "force", state], env=env, capture_output=True, timeout=5)
    # Optional HDMI CEC fallback if cec-client exists
    cec_cmd = "on 0" if on else "standby 0"
    if subprocess.run(["which", "cec-client"], capture_output=True).returncode == 0:
        try:
            subprocess.run(["sh", "-c", f"echo '{cec_cmd}' | cec-client -s -d 1"], capture_output=True, timeout=5)
        except Exception:
            pass


def _capture_and_upload_screenshot() -> None:
    import base64
    env = {**os.environ, "DISPLAY": ":0", "XAUTHORITY": "/root/.Xauthority"}
    tmp_jpg = "/tmp/framepad_kiosk_shot.jpg"
    ok = False
    for cmd in (
        ["scrot", "-q", "72", "-o", tmp_jpg],
        ["import", "-window", "root", "-quality", "72", tmp_jpg],
    ):
        try:
            if subprocess.run(cmd, env=env, capture_output=True, timeout=8).returncode == 0 and os.path.isfile(tmp_jpg):
                ok = True
                break
        except Exception:
            continue
    if not ok:
        print("[agent] screenshot tool (scrot/import) not installed", flush=True)
        return
    try:
        raw = open(tmp_jpg, "rb").read()
        post_json(f"{SERVER_BASE}/display/clients/screenshot", {"client": CLIENT_ID, "image_base64": base64.b64encode(raw).decode("ascii")}, timeout=10.0)
        print(f"[agent] screenshot uploaded ({len(raw)} bytes)", flush=True)
    except Exception as exc:
        print(f"[agent] screenshot upload error: {exc}", flush=True)


def _self_update_agent() -> None:
    import hashlib
    tmp_py = "/tmp/kiosk_agent_new.py"
    target = os.path.abspath(__file__)
    try:
        req = urllib.request.Request(f"{SERVER_BASE}/updates/kiosk-agent", headers={"User-Agent": f"FramePad-Kiosk/{AGENT_VERSION}"})
        with urllib.request.urlopen(req, timeout=15.0) as r:
            raw = r.read()
            expected = str(r.headers.get("X-FramePad-SHA256") or "").strip().lower()
        if not expected or hashlib.sha256(raw).hexdigest().lower() != expected:
            print("[agent] self-update missing/mismatched SHA256, abort", flush=True)
            return
        with open(tmp_py, "wb") as f:
            f.write(raw)
        if subprocess.run(["python3", "-m", "py_compile", tmp_py], capture_output=True).returncode != 0:
            print("[agent] self-update syntax check failed, abort", flush=True)
            return
        os.chmod(tmp_py, 0o755)
        os.replace(tmp_py, target)
        print("[agent] self-updated, restarting service...", flush=True)
        subprocess.Popen(["sh", "-c", "sleep 1; systemctl restart framepad-kiosk-agent.service"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    except Exception as exc:
        print(f"[agent] self-update error: {exc}", flush=True)


def _handle_remote_command(cmd_obj: dict) -> None:
    cmd = str((cmd_obj or {}).get("cmd") or "").strip()
    print(f"[agent] remote command: {cmd}", flush=True)
    if cmd in ("restart_kiosk", "reload_browser"):
        subprocess.run(["systemctl", "restart", "framepad-kiosk.service"], timeout=20)
    elif cmd == "screen_on":
        _set_screen_power(True)
    elif cmd == "screen_off":
        _set_screen_power(False)
    elif cmd == "capture_screenshot":
        _capture_and_upload_screenshot()
    elif cmd == "update_agent":
        _self_update_agent()
    elif cmd == "reboot_device":
        subprocess.run(["reboot"], timeout=10)


_LAST_SCHED_ON: bool | None = None
_LAST_PRESENCE_ON: bool | None = None


def _enforce_presence_policy() -> None:
    global _LAST_PRESENCE_ON
    try:
        pr = get_json(f"{SERVER_BASE}/display/hub/ext/presence")
        if not pr or not pr.get("ok"):
            return
        if not (pr.get("policy") or {}).get("enabled"):
            _LAST_PRESENCE_ON = None
            return
        want_on = bool(pr.get("screen_should_be_on", True))
        if _LAST_PRESENCE_ON is None or want_on != _LAST_PRESENCE_ON:
            _set_screen_power(want_on)
            _LAST_PRESENCE_ON = want_on
    except Exception:
        pass


def _enforce_screen_schedule(sched: str) -> None:
    global _LAST_SCHED_ON
    m = re.match(r"^(\d{2}):(\d{2})-(\d{2}):(\d{2})$", str(sched or "").strip())
    if not m:
        return
    s_min = int(m.group(1)) * 60 + int(m.group(2))
    e_min = int(m.group(3)) * 60 + int(m.group(4))
    lt = time.localtime()
    cur = lt.tm_hour * 60 + lt.tm_min
    is_on = (s_min <= cur < e_min) if s_min < e_min else (cur >= s_min or cur < e_min)
    if _LAST_SCHED_ON is None or is_on != _LAST_SCHED_ON:
        _set_screen_power(is_on)
        _LAST_SCHED_ON = is_on


def main() -> None:
    last_report = 0.0
    last_sched = 0.0
    last_ver = load_last_version()
    while True:
        now = time.time()
        avail_modes: set[str] = set()
        if now - last_report >= 30.0:
            try:
                rep = build_report()
                avail_modes = {m["mode"] for m in rep.get("modes") or []}
                resp = post_json(f"{SERVER_BASE}/display/report", rep)
                if resp and resp.get("ok"):
                    last_report = now
                    cur_ver = int((resp.get("desired") or {}).get("version") or 1)
                    if last_ver < 0:
                        last_ver = cur_ver
                        save_last_version(last_ver)
            except Exception as exc:
                print(f"[agent] report error: {exc}", flush=True)

        try:
            cfg = get_json(f"{SERVER_BASE}/display/config?client={CLIENT_ID}&poll_cmds=1")
            if cfg and cfg.get("ok"):
                for cmd_obj in (cfg.get("commands_to_run") or []):
                    try:
                        _handle_remote_command(cmd_obj)
                    except Exception as exc:
                        print(f"[agent] cmd error: {exc}", flush=True)
                ver = int((cfg.get("desired") or {}).get("version") or 1)
                if last_ver < 0:
                    last_ver = ver
                    save_last_version(last_ver)
                elif ver > last_ver:
                    if not avail_modes:
                        avail_modes = {m["mode"] for m in (read_xrandr().get("modes") or [])}
                    apply_desired(cfg, avail_modes)
                    last_ver = ver
                    save_last_version(last_ver)
                    last_report = 0.0  # force immediate report after switching
                sched = str((cfg.get("desired") or {}).get("screen_schedule") or "")
                if sched and now - last_sched >= 60.0:
                    _enforce_screen_schedule(sched)
                    _enforce_presence_policy()
                    last_sched = now
                elif now - last_sched >= 60.0:
                    _enforce_presence_policy()
                    last_sched = now
        except Exception as exc:
            print(f"[agent] poll error: {exc}", flush=True)

        time.sleep(5)


if __name__ == "__main__":
    main()
