#!/usr/bin/env python3
import concurrent.futures
import json
import os
import re
import subprocess
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if BASE_DIR not in sys.path:
    sys.path.insert(0, BASE_DIR)

from config.shared_config import ensure_config, get_config_mtime

SIZE_RE = re.compile(r"([0-9][0-9,]*(?:\.[0-9]+)?)\s*([KMGT]i?B|B)", re.I)
TEMP_RE = re.compile(r"(-?[0-9]+(?:\.[0-9]+)?)\s*C")


def build_snmp_auth(node: dict, timeout_sec: int, retries: int) -> list[str]:
    ver = str(node.get("version", "v3")).lower()
    if ver not in ("v1", "v2c", "v3", "1", "2c", "3"):
        raise ValueError(f"不支持的 SNMP 版本: {ver}")
    host = str(node.get("host", "")).strip()
    if not host or host.startswith("-"):
        raise ValueError("SNMP host 格式非法")
    port = int(node.get("port", 161) or 161)
    if ":" in host and not host.startswith("["):
        target = f"[{host}]:{port}" if port != 161 else host
    else:
        target = f"{host}:{port}" if port != 161 else host
    base = ["-On", "-t", str(max(1, int(timeout_sec))), "-r", str(max(0, int(retries)))]
    if ver in ("2c", "v2c", "1", "v1"):
        vflag = "-v1" if ver in ("1", "v1") else "-v2c"
        comm = str(node.get("community", "public") or "public")
        return [*base, vflag, "-c", comm, "--", target]

    sec = str(node.get("security_level", "authPriv") or "authPriv")
    if sec not in ("authPriv", "authNoPriv", "noAuthNoPriv"):
        sec = "authPriv"
    user = str(node.get("username", "framepad") or "framepad")
    args = [*base, "-v3", "-l", sec, "-u", user]
    if sec in ("authNoPriv", "authPriv"):
        auth_proto = str(node.get("auth_proto", "SHA") or "SHA").upper()
        if auth_proto not in ("MD5", "SHA", "SHA-224", "SHA-256", "SHA-384", "SHA-512"):
            raise ValueError(f"不支持的 auth_proto: {auth_proto}")
        auth_pass = str(node.get("auth_pass", "") or "")
        args.extend(["-a", auth_proto, "-A", auth_pass])
    if sec == "authPriv":
        priv_proto = str(node.get("priv_proto", "AES") or "AES").upper()
        if priv_proto not in ("DES", "AES", "AES-192", "AES-256"):
            raise ValueError(f"不支持的 priv_proto: {priv_proto}")
        priv_pass = str(node.get("priv_pass", "") or "")
        args.extend(["-x", priv_proto, "-X", priv_pass])
    args.extend(["--", target])
    return args


def run_snmp(args: list[str], cmd: str = "snmpwalk", timeout: int | None = None) -> str:
    if timeout is None:
        # Derive timeout from -t / -r in args so larger user timeouts aren't prematurely killed
        t_val = 2
        r_val = 1
        try:
            if "-t" in args:
                t_val = int(args[args.index("-t") + 1])
            if "-r" in args:
                r_val = int(args[args.index("-r") + 1])
        except Exception:
            pass
        timeout = max(18, t_val * (r_val + 1) * 4 + 6)
    proc = subprocess.run([cmd, *args], capture_output=True, text=True, timeout=timeout)
    if proc.returncode != 0:
        raise RuntimeError(proc.stderr.strip() or f"{cmd} failed ({proc.returncode})")
    return proc.stdout


def parse_snmp_lines(raw: str) -> dict[str, str]:
    out: dict[str, str] = {}
    for line in raw.splitlines():
        if " = " not in line:
            continue
        oid, val_part = line.split(" = ", 1)
        oid = oid.strip()
        if ": " in val_part:
            _, val = val_part.split(": ", 1)
        else:
            val = val_part
        val = val.strip()
        if val.startswith('"') and val.endswith('"') and len(val) >= 2:
            val = val[1:-1]
        out[oid] = val
    return out


def to_int(val: str | None, default: int = 0) -> int:
    if not val:
        return default
    try:
        return int(float(val))
    except ValueError:
        return default


def parse_size_bytes(val: str | None) -> int:
    if not val:
        return 0
    m = SIZE_RE.search(val)
    if not m:
        return 0
    num = float(m.group(1).replace(",", ""))
    unit = m.group(2).upper().replace("IB", "B")
    mult = {"B": 1, "KB": 1024, "MB": 1024**2, "GB": 1024**3, "TB": 1024**4}.get(unit, 1)
    return int(num * mult)


def parse_temp_c(val: str | None) -> float | None:
    if not val:
        return None
    m = TEMP_RE.search(val)
    if not m:
        return None
    try:
        return round(float(m.group(1)), 1)
    except ValueError:
        return None


class RateTracker:
    def __init__(self) -> None:
        self._lock = threading.Lock()
        self._prev_cpu: dict[str, tuple[int, int]] = {}
        self._prev_net: dict[str, tuple[float, int, int]] = {}

    def cpu_pct(self, key: str, total_ticks: int, idle_ticks: int, fallback_pct: float) -> float:
        with self._lock:
            prev = self._prev_cpu.get(key)
            self._prev_cpu[key] = (total_ticks, idle_ticks)
        if not prev:
            return round(fallback_pct, 1)
        dt = total_ticks - prev[0]
        di = idle_ticks - prev[1]
        if dt <= 0:
            return round(fallback_pct, 1)
        return round(max(0.0, min(100.0, (1.0 - di / dt) * 100.0)), 1)

    def net_rates(self, key: str, now: float, rx_bytes: int, tx_bytes: int) -> tuple[float, float]:
        with self._lock:
            prev = self._prev_net.get(key)
            self._prev_net[key] = (now, rx_bytes, tx_bytes)
        if not prev:
            return 0.0, 0.0
        dt = now - prev[0]
        if dt <= 0.1:
            return 0.0, 0.0
        drx = rx_bytes - prev[1]
        dtx = tx_bytes - prev[2]
        if drx < 0 or dtx < 0:
            return 0.0, 0.0
        return round(drx / dt, 1), round(dtx / dt, 1)


TRACKER = RateTracker()


def poll_linux_or_generic(node: dict, timeout_sec: int, retries: int) -> dict:
    name = str(node.get("name", "NAS"))
    node_id = str(node.get("id", name))
    hide_core = bool(node.get("hide_core_temps", True))
    skip_export = bool(node.get("skip_export_mounts", True))
    auth = build_snmp_auth(node, timeout_sec, retries)
    now = time.monotonic()

    cpu_raw_txt = run_snmp([*auth, ".1.3.6.1.4.1.2021.11"])
    mem_raw_txt = run_snmp([*auth, ".1.3.6.1.4.1.2021.4"])
    cpu_mem_raw = parse_snmp_lines(cpu_raw_txt + "\n" + mem_raw_txt)

    idle_fallback = max(0.0, 100.0 - to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.11.11.0"), 100))
    raw_user = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.11.50.0"))
    raw_nice = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.11.51.0"))
    raw_sys = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.11.52.0"))
    raw_idle = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.11.53.0"))
    raw_wait = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.11.54.0"))
    raw_kern = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.11.55.0"))
    raw_irq = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.11.56.0"))
    total_ticks = raw_user + raw_nice + raw_sys + raw_idle + raw_wait + raw_kern + raw_irq
    cpu_pct = TRACKER.cpu_pct(node_id, total_ticks, raw_idle + raw_wait, idle_fallback) if total_ticks > 0 else idle_fallback

    mem_total = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.4.5.0"))
    mem_avail = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.4.6.0"))
    mem_buf = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.4.14.0"))
    mem_cache = to_int(cpu_mem_raw.get(".1.3.6.1.4.1.2021.4.15.0"))
    mem_used = max(0, mem_total - mem_avail - mem_buf - mem_cache)
    mem_pct = round((mem_used / mem_total) * 100.0, 1) if mem_total > 0 else 0.0

    sensors = []
    try:
        sensors_raw = parse_snmp_lines(run_snmp([*auth, ".1.3.6.1.4.1.2021.13.16.2.1"]))
        seen_labels = set()
        for oid, label in sorted(sensors_raw.items()):
            if not oid.startswith(".1.3.6.1.4.1.2021.13.16.2.1.2."):
                continue
            idx = oid.rsplit(".", 1)[-1]
            val_mc = to_int(sensors_raw.get(f".1.3.6.1.4.1.2021.13.16.2.1.3.{idx}"), -1)
            if val_mc <= 0:
                continue
            if hide_core and (label.startswith("Core ") or label == "temp1"):
                continue
            clean = label.replace(":temp1", "").replace("acpitz-acpi-0", "主板").replace("drivetemp-", "硬盘 ")
            if clean in seen_labels:
                continue
            seen_labels.add(clean)
            sensors.append({"label": f"[{name}] {clean}", "value": round(val_mc / 1000.0, 1), "type": "temperature_core"})
    except Exception:
        pass

    stor_raw = parse_snmp_lines(run_snmp([*auth, ".1.3.6.1.2.1.25.2.3.1"]))
    fs_list = []
    disk_num = 0
    for oid, descr in sorted(stor_raw.items(), key=lambda kv: int(kv[0].rsplit(".", 1)[-1]) if kv[0].rsplit(".", 1)[-1].isdigit() else 0):
        if not oid.startswith(".1.3.6.1.2.1.25.2.3.1.3."):
            continue
        idx = oid.rsplit(".", 1)[-1]
        if descr in ("Physical memory", "Virtual memory", "Memory buffers", "Cached memory", "Shared memory", "Swap space", "Available memory", "/run", "/dev/shm", "/run/lock", "/tmp"):
            continue
        if skip_export and descr.startswith("/export/"):
            continue
        if descr == "/":
            mnt = f"[{name}] /"
        elif descr.startswith("/srv/dev-disk-by-"):
            disk_num += 1
            mnt = f"[{name}] 盘{disk_num}"
        else:
            mnt = f"[{name}] {descr}"
        unit = to_int(stor_raw.get(f".1.3.6.1.2.1.25.2.3.1.4.{idx}"))
        size_u = to_int(stor_raw.get(f".1.3.6.1.2.1.25.2.3.1.5.{idx}"))
        used_u = to_int(stor_raw.get(f".1.3.6.1.2.1.25.2.3.1.6.{idx}"))
        size_b = unit * size_u
        used_b = unit * used_u
        if size_b <= 0:
            continue
        fs_list.append({
            "mnt_point": mnt,
            "size": size_b,
            "used": used_b,
            "percent": round((used_b / size_b) * 100.0, 1),
        })

    net_raw = parse_snmp_lines(
        run_snmp([*auth, ".1.3.6.1.2.1.31.1.1.1.1"]) + "\n"
        + run_snmp([*auth, ".1.3.6.1.2.1.31.1.1.1.6"]) + "\n"
        + run_snmp([*auth, ".1.3.6.1.2.1.31.1.1.1.10"])
    )
    nets = []
    for oid, ifname in sorted(net_raw.items()):
        if not oid.startswith(".1.3.6.1.2.1.31.1.1.1.1."):
            continue
        if ifname == "lo" or ifname.startswith(("docker", "veth", "br", "virbr")):
            continue
        idx = oid.rsplit(".", 1)[-1]
        rx_b = to_int(net_raw.get(f".1.3.6.1.2.1.31.1.1.1.6.{idx}"))
        tx_b = to_int(net_raw.get(f".1.3.6.1.2.1.31.1.1.1.10.{idx}"))
        rx_rate, tx_rate = TRACKER.net_rates(f"{node_id}:{ifname}", now, rx_b, tx_b)
        nets.append({
            "interface_name": f"{node_id}-{ifname}",
            "bytes_recv_rate_per_sec": rx_rate,
            "bytes_sent_rate_per_sec": tx_rate,
        })

    return {"id": node_id, "name": name, "cpu": cpu_pct, "mem": mem_pct, "sensors": sensors, "fs": fs_list, "network": nets}


def poll_qnap(node: dict, timeout_sec: int, retries: int) -> dict:
    name = str(node.get("name", "威联通"))
    node_id = str(node.get("id", name))
    auth = build_snmp_auth(node, timeout_sec, retries)
    now = time.monotonic()

    scalars = run_snmp([
        *auth,
        ".1.3.6.1.4.1.24681.1.2.1.0",
        ".1.3.6.1.4.1.24681.1.2.2.0",
        ".1.3.6.1.4.1.24681.1.2.3.0",
        ".1.3.6.1.4.1.24681.1.2.5.0",
        ".1.3.6.1.4.1.24681.1.2.6.0",
    ], cmd="snmpget")
    sys_raw = parse_snmp_lines(
        scalars + "\n"
        + run_snmp([*auth, ".1.3.6.1.4.1.24681.1.2.11"]) + "\n"
        + run_snmp([*auth, ".1.3.6.1.4.1.24681.1.2.17"])
    )
    cpu_str = sys_raw.get(".1.3.6.1.4.1.24681.1.2.1.0", "0").replace("%", "").strip()
    try:
        cpu_pct = round(float(cpu_str), 1)
    except ValueError:
        cpu_pct = 0.0

    mem_total_b = parse_size_bytes(sys_raw.get(".1.3.6.1.4.1.24681.1.2.2.0"))
    mem_free_b = parse_size_bytes(sys_raw.get(".1.3.6.1.4.1.24681.1.2.3.0"))
    mem_pct = round(((mem_total_b - mem_free_b) / mem_total_b) * 100.0, 1) if mem_total_b > 0 else 0.0

    sensors = []
    cpu_t = parse_temp_c(sys_raw.get(".1.3.6.1.4.1.24681.1.2.5.0"))
    if cpu_t is not None:
        sensors.append({"label": f"[{name}] CPU", "value": cpu_t, "type": "temperature_core"})
    sys_t = parse_temp_c(sys_raw.get(".1.3.6.1.4.1.24681.1.2.6.0"))
    if sys_t is not None:
        sensors.append({"label": f"[{name}] 系统", "value": sys_t, "type": "temperature_core"})

    for oid, hd_name in sorted(sys_raw.items()):
        if not oid.startswith(".1.3.6.1.4.1.24681.1.2.11.1.2."):
            continue
        idx = oid.rsplit(".", 1)[-1]
        t_val = parse_temp_c(sys_raw.get(f".1.3.6.1.4.1.24681.1.2.11.1.3.{idx}"))
        if t_val is None:
            continue
        model = sys_raw.get(f".1.3.6.1.4.1.24681.1.2.11.1.5.{idx}", "").strip()
        short_model = model.split("-")[0][:10] if model and model != "--" else ""
        label = f"[{name}] {hd_name}" + (f" ({short_model})" if short_model else "")
        sensors.append({"label": label, "value": t_val, "type": "temperature_hdd"})

    fs_list = []
    for oid, vol_descr in sorted(sys_raw.items()):
        if not oid.startswith(".1.3.6.1.4.1.24681.1.2.17.1.2."):
            continue
        idx = oid.rsplit(".", 1)[-1]
        total_b = parse_size_bytes(sys_raw.get(f".1.3.6.1.4.1.24681.1.2.17.1.4.{idx}"))
        free_b = parse_size_bytes(sys_raw.get(f".1.3.6.1.4.1.24681.1.2.17.1.5.{idx}"))
        if total_b <= 0:
            continue
        used_b = max(0, total_b - free_b)
        short_name = vol_descr.replace("[Volume ", "").split(",")[0].strip("[] ")
        fs_list.append({
            "mnt_point": f"[{name}] {short_name}",
            "size": total_b,
            "used": used_b,
            "percent": round((used_b / total_b) * 100.0, 1),
        })

    net_raw = parse_snmp_lines(
        run_snmp([*auth, ".1.3.6.1.2.1.31.1.1.1.1"]) + "\n"
        + run_snmp([*auth, ".1.3.6.1.2.1.31.1.1.1.6"]) + "\n"
        + run_snmp([*auth, ".1.3.6.1.2.1.31.1.1.1.10"])
    )
    nets = []
    for oid, ifname in sorted(net_raw.items()):
        if not oid.startswith(".1.3.6.1.2.1.31.1.1.1.1."):
            continue
        if not ifname.startswith("eth"):
            continue
        idx = oid.rsplit(".", 1)[-1]
        rx_b = to_int(net_raw.get(f".1.3.6.1.2.1.31.1.1.1.6.{idx}"))
        tx_b = to_int(net_raw.get(f".1.3.6.1.2.1.31.1.1.1.10.{idx}"))
        rx_rate, tx_rate = TRACKER.net_rates(f"{node_id}:{ifname}", now, rx_b, tx_b)
        nets.append({
            "interface_name": f"{node_id}-{ifname}",
            "bytes_recv_rate_per_sec": rx_rate,
            "bytes_sent_rate_per_sec": tx_rate,
        })

    return {"id": node_id, "name": name, "cpu": cpu_pct, "mem": mem_pct, "sensors": sensors, "fs": fs_list, "network": nets}


def poll_node(node: dict, timeout_sec: int = 2, retries: int = 1) -> dict:
    tpl = str(node.get("template", "linux_omv")).lower()
    if tpl == "qnap_qts":
        return poll_qnap(node, timeout_sec, retries)
    return poll_linux_or_generic(node, timeout_sec, retries)


class SnapshotStore:
    def __init__(self) -> None:
        self._lock = threading.Lock()
        self.quicklook = {"cpu": 0.0, "mem": 0.0}
        self.sensors: list[dict] = []
        self.fs: list[dict] = []
        self.network: list[dict] = []
        self.nodes_status: list[dict] = []
        self.ready = False
        self.updated_at = 0.0

    def refresh_once(self, cfg: dict) -> float:
        snmp_cfg = cfg.get("snmp", {})
        poll_sec = max(2.0, float(snmp_cfg.get("poll_interval_sec", 5)))
        timeout_sec = int(snmp_cfg.get("timeout_sec", 2) or 2)
        retries = int(snmp_cfg.get("retries", 1) or 1)
        nodes = [n for n in snmp_cfg.get("nodes", []) if n.get("enabled", True) and n.get("host")]

        if not nodes:
            with self._lock:
                self.quicklook = {"cpu": 0.0, "mem": 0.0}
                self.sensors = []
                self.fs = []
                self.network = []
                self.nodes_status = []
                self.ready = False
            return poll_sec

        results = []
        statuses = []
        with concurrent.futures.ThreadPoolExecutor(max_workers=min(6, len(nodes))) as pool:
            futs = {pool.submit(poll_node, n, timeout_sec, retries): n for n in nodes}
            for fut, n in futs.items():
                try:
                    fut_timeout = max(25, timeout_sec * (retries + 1) * 12)
                    res = fut.result(timeout=fut_timeout)
                    results.append(res)
                    statuses.append({
                        "id": n.get("id"),
                        "name": n.get("name"),
                        "host": n.get("host"),
                        "ok": True,
                        "cpu": res["cpu"],
                        "mem": res["mem"],
                        "sensors_count": len(res["sensors"]),
                        "fs_count": len(res["fs"]),
                    })
                except Exception as exc:
                    print(f"SNMP poll error ({n.get('name')}@{n.get('host')}): {exc}", flush=True)
                    statuses.append({
                        "id": n.get("id"),
                        "name": n.get("name"),
                        "host": n.get("host"),
                        "ok": False,
                        "error": str(exc),
                    })

        if results:
            cpu_mode = snmp_cfg.get("cpu_aggregate", "avg")
            mem_mode = snmp_cfg.get("mem_aggregate", "avg")
            agg_cpu = max(r["cpu"] for r in results) if cpu_mode == "max" else round(sum(r["cpu"] for r in results) / len(results), 1)
            agg_mem = max(r["mem"] for r in results) if mem_mode == "max" else round(sum(r["mem"] for r in results) / len(results), 1)
            sensors = [s for r in results for s in r["sensors"]]
            fs_list = [f for r in results for f in r["fs"]]
            nets = [n for r in results for n in r["network"]]
            with self._lock:
                self.quicklook = {"cpu": round(agg_cpu, 1), "mem": round(agg_mem, 1)}
                self.sensors = sensors
                self.fs = fs_list
                self.network = nets
                self.nodes_status = statuses
                self.ready = True
                self.updated_at = time.time()
        else:
            with self._lock:
                self.nodes_status = statuses
                if nodes:
                    self.ready = False
        return poll_sec


STORE = SnapshotStore()


def poller_loop() -> None:
    cfg = ensure_config()
    last_mtime = get_config_mtime()
    while True:
        cur_mtime = get_config_mtime()
        if cur_mtime != last_mtime:
            cfg = ensure_config()
            last_mtime = cur_mtime
        poll_sec = 5.0
        try:
            poll_sec = STORE.refresh_once(cfg)
        except Exception as exc:
            print(f"Poll loop error: {exc}", flush=True)
        time.sleep(poll_sec)


class Handler(BaseHTTPRequestHandler):
    def log_message(self, format: str, *args) -> None:
        return

    def do_GET(self) -> None:
        path = self.path.split("?")[0]
        with STORE._lock:
            ready = STORE.ready
            if path == "/api/4/quicklook":
                payload = STORE.quicklook
            elif path == "/api/4/sensors":
                payload = STORE.sensors
            elif path == "/api/4/fs":
                payload = STORE.fs
            elif path == "/api/4/network":
                payload = STORE.network
            elif path in ("/health", "/api/4/summary"):
                payload = {
                    "ok": ready,
                    "updated_at": STORE.updated_at,
                    "quicklook": STORE.quicklook,
                    "nodes": STORE.nodes_status,
                }
            else:
                self.send_response(404)
                self.end_headers()
                return

        if not ready and path not in ("/health", "/api/4/summary"):
            self.send_response(503)
            self.end_headers()
            return

        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        try:
            self.wfile.write(body)
        except (BrokenPipeError, ConnectionResetError):
            pass


def main() -> None:
    cfg = ensure_config()
    port = int(cfg.get("snmp", {}).get("listen_port", 61208) or 61208)
    t = threading.Thread(target=poller_loop, daemon=True)
    t.start()
    class _FastSnmpServer(ThreadingHTTPServer):
        request_queue_size = 64
        daemon_threads = True
    server = _FastSnmpServer(("0.0.0.0", port), Handler)
    print(f"FramePad Dual-NAS SNMP bridge listening on 0.0.0.0:{port} (backlog=64)", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
