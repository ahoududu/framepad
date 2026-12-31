#!/usr/bin/env python3
import argparse
import base64
import hmac
import importlib.util
import json
import os
import re
import socket
import subprocess
import sys
import threading
import time
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if BASE_DIR not in sys.path:
    sys.path.insert(0, BASE_DIR)

from config.shared_config import CACHE_DIR, SERVICES_DIR, STATIC_DIR, ensure_config, save_config, validate_and_sanitize_config

STATIC_INDEX = os.path.join(STATIC_DIR, "index.html")
PHOTO_META = os.path.join(CACHE_DIR, "meta.json")
PHOTO_CATALOG = os.path.join(CACHE_DIR, "catalog.txt")
THUMBS_DIR = os.path.join(CACHE_DIR, "thumbs")
FLOORPLAN_DIR = os.path.join(CACHE_DIR, "floorplan")
SAFE_FP_NAME_RE = re.compile(r"^[A-Za-z0-9][A-Za-z0-9._-]{0,80}\.(png|jpg|jpeg|webp|json)$", re.IGNORECASE)
FP_MIME_MAP = {
    ".png": "image/png",
    ".jpg": "image/jpeg",
    ".jpeg": "image/jpeg",
    ".webp": "image/webp",
    ".json": "application/json; charset=utf-8",
}
SNMP_SCRIPT = os.path.join(SERVICES_DIR, "nas_snmp_bridge.py")
PHOTO_SCRIPT = os.path.join(SERVICES_DIR, "photo_server.py")
DEVICE_SCRIPT = os.path.join(SERVICES_DIR, "device_manager.py")
UPDATER_SCRIPT = os.path.join(SERVICES_DIR, "self_updater.py")

MANAGED_UNITS = [
    "framepad-nas-snmp.service",
    "framepad-photo-index.service",
    "framepad-photo-scan.timer",
    "framepad-photo-scan.service",
    "glances.service",
    "nginx.service",
]

CONFIG_OP_LOCK = threading.Lock()
SCAN_STATE = {"running": False, "last_error": ""}

_snmp_spec = importlib.util.spec_from_file_location("framepad_nas_snmp", SNMP_SCRIPT)
_snmp_mod = importlib.util.module_from_spec(_snmp_spec)
_snmp_spec.loader.exec_module(_snmp_mod)

_photo_spec = importlib.util.spec_from_file_location("framepad_photo_server", PHOTO_SCRIPT)
_photo_mod = importlib.util.module_from_spec(_photo_spec)
_photo_spec.loader.exec_module(_photo_mod)

_device_spec = importlib.util.spec_from_file_location("framepad_device_manager", DEVICE_SCRIPT)
_device_mod = importlib.util.module_from_spec(_device_spec)
_device_spec.loader.exec_module(_device_mod)

_updater_mod = None
if os.path.isfile(UPDATER_SCRIPT):
    _upd_spec = importlib.util.spec_from_file_location("framepad_self_updater", UPDATER_SCRIPT)
    _updater_mod = importlib.util.module_from_spec(_upd_spec)
    _upd_spec.loader.exec_module(_updater_mod)


def _start_auto_update_loop() -> None:
    if _updater_mod is None:
        return

    def _loop() -> None:
        time.sleep(25)
        while True:
            try:
                cfg_now = ensure_config()
                uc = cfg_now.get("updater") or {}
                if bool(uc.get("auto_check", True)):
                    res = _updater_mod.check_latest_release()
                    if res.get("ok") and bool(uc.get("auto_apply", False)):
                        latest = res.get("latest") or {}
                        if latest.get("has_newer"):
                            _updater_mod.apply_update(latest=latest, restart_admin_async=True)
                hours = max(1, min(168, int(uc.get("check_interval_hours", 12) or 12)))
            except Exception as exc:
                print(f"[auto-update] loop error: {exc}", flush=True)
                hours = 12
            time.sleep(hours * 3600)

    threading.Thread(target=_loop, daemon=True).start()


def run_cmd(cmd: list[str], timeout: int = 15) -> tuple[int, str, str]:
    p = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
    return p.returncode, p.stdout.strip(), p.stderr.strip()


def unit_exists(unit: str) -> bool:
    rc, out, _ = run_cmd(["systemctl", "list-unit-files", unit, "--no-legend"])
    return rc == 0 and bool(out.strip())


def get_unit_status(unit: str) -> dict:
    rc, out, err = run_cmd([
        "systemctl",
        "show",
        unit,
        "--property=Id,ActiveState,SubState,UnitFileState,MainPID,MemoryCurrent,ActiveEnterTimestamp",
    ])
    info = {
        "unit": unit,
        "active": False,
        "ActiveState": "unknown",
        "SubState": "",
        "UnitFileState": "",
        "MainPID": "0",
        "memory_mb": 0.0,
    }
    if rc != 0:
        info["error"] = err
        return info
    for line in out.splitlines():
        if "=" in line:
            k, v = line.split("=", 1)
            info[k] = v
    info["active"] = info.get("ActiveState") == "active"
    try:
        mem_b = int(info.get("MemoryCurrent", "0") or 0)
        if 0 < mem_b < 2**60:
            info["memory_mb"] = round(mem_b / (1024 * 1024), 1)
    except ValueError:
        pass
    return info


def get_host_stats(cfg: dict | None = None) -> dict:
    photo = (cfg or ensure_config()).get("photo", {})
    df_targets = ["/"]
    for p in list(photo.get("roots", [])) + list(photo.get("video_roots", [])):
        p_str = str(p).strip()
        try:
            if p_str and os.path.exists(p_str) and p_str not in df_targets:
                df_targets.append(p_str)
        except OSError:
            pass
    try:
        rc_df, df_out, _ = run_cmd(["df", "-hP", *df_targets], timeout=4)
    except Exception:
        rc_df, df_out = 1, ""
    mounts = []
    seen_mounts = set()
    if rc_df == 0:
        for line in df_out.splitlines()[1:]:
            parts = line.split(None, 5)
            if len(parts) >= 6:
                mnt = parts[5]
                if mnt in seen_mounts:
                    continue
                seen_mounts.add(mnt)
                mounts.append({
                    "fs": parts[0],
                    "size": parts[1],
                    "used": parts[2],
                    "avail": parts[3],
                    "pct": parts[4],
                    "mount": mnt,
                })
    with open("/proc/loadavg", "r", encoding="utf-8") as f:
        load = " ".join(f.read().split()[:3])
    mem_total_kb = mem_avail_kb = 0
    with open("/proc/meminfo", "r", encoding="utf-8") as f:
        for line in f:
            if line.startswith("MemTotal:"):
                mem_total_kb = int(line.split()[1])
            elif line.startswith("MemAvailable:"):
                mem_avail_kb = int(line.split()[1])
    mem_used_mb = round((mem_total_kb - mem_avail_kb) / 1024.0, 1)
    mem_total_mb = round(mem_total_kb / 1024.0, 1)
    return {"loadavg": load, "mem_used_mb": mem_used_mb, "mem_total_mb": mem_total_mb, "mounts": mounts}


def get_photo_meta() -> dict:
    meta = {"total_count": 0, "video_count": 0, "per_root_counts": {}, "last_scan_at": 0, "duration_sec": 0, "catalog_bytes": 0}
    if os.path.exists(PHOTO_META):
        try:
            with open(PHOTO_META, "r", encoding="utf-8") as f:
                meta.update(json.load(f))
        except Exception:
            pass
    elif os.path.exists(PHOTO_CATALOG):
        try:
            with open(PHOTO_CATALOG, "r", encoding="utf-8") as f:
                meta["total_count"] = sum(1 for line in f if line.strip())
            meta["catalog_bytes"] = os.path.getsize(PHOTO_CATALOG)
        except OSError:
            pass
    meta["scanning"] = SCAN_STATE["running"]
    meta["scan_error"] = SCAN_STATE["last_error"]
    t_cnt = 0
    t_bytes = 0
    if os.path.isdir(THUMBS_DIR):
        for r, _, fs in os.walk(THUMBS_DIR):
            for fn in fs:
                if not fn.endswith(".tmp"):
                    t_cnt += 1
                    try:
                        t_bytes += os.path.getsize(os.path.join(r, fn))
                    except OSError:
                        pass
    meta["thumbs_count"] = t_cnt
    meta["thumbs_mb"] = round(t_bytes / (1024 * 1024), 1)
    return meta


def fetch_local_json(port: int, path: str) -> dict | list | None:
    try:
        with urllib.request.urlopen(f"http://127.0.0.1:{port}{path}", timeout=2.5) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except Exception:
        return None


def render_nginx_files(cfg: dict) -> list[str]:
    warnings = []
    photo = cfg.get("photo", {})
    roots = [str(r).rstrip("/") for r in photo.get("roots", ["/media/photo"]) if str(r).strip()]
    if not roots:
        roots = ["/media/photo"]
    web_prefix = "/" + str(photo.get("web_prefix", "/framepad-photos")).strip("/")
    if web_prefix == "/":
        web_prefix = "/framepad-photos"
    photo_port = int(photo.get("listen_port", 61209) or 61209)
    max_age = max(0, int(photo.get("cache_max_age_sec", 604800) or 0))
    video_roots = [str(r).rstrip("/") for r in photo.get("video_roots", ["/media/video"]) if str(r).strip()]

    snippet_path = "/etc/nginx/snippets/framepad-photo-locations.conf"
    site_path = "/etc/nginx/conf.d/framepad-photo.conf"
    kodbox_path = "/etc/nginx/conf.d/kodbox.conf"

    os.makedirs(os.path.dirname(snippet_path), exist_ok=True)
    os.makedirs(os.path.dirname(site_path), exist_ok=True)

    old_snippet = open(snippet_path, "rb").read() if os.path.exists(snippet_path) else None
    old_site = open(site_path, "rb").read() if os.path.exists(site_path) else None

    media_blocks_prefixed = []
    media_blocks_root = []
    for idx, r in enumerate(roots):
        if not os.path.isdir(r):
            warnings.append(f"照片目录不存在：{r}")
        seg = "media" if idx == 0 else f"media-{idx}"
        cache_p = (
            f'    expires {max_age}s;\n    add_header Cache-Control "public, max-age={max_age}";'
            if max_age > 0
            else '    add_header Cache-Control "no-cache";'
        )
        cache_r = (
            f'        expires {max_age}s;\n        add_header Cache-Control "public, max-age={max_age}";'
            if max_age > 0
            else '        add_header Cache-Control "no-cache";'
        )
        media_blocks_prefixed.append(
            f"location {web_prefix}/{seg}/ {{\n"
            f"    alias {r}/;\n"
            f"    autoindex off;\n"
            f"    sendfile on;\n"
            f"    tcp_nopush on;\n"
            f"{cache_p}\n"
            f"}}"
        )
        media_blocks_root.append(
            f"    location /{seg}/ {{\n"
            f"        alias {r}/;\n"
            f"        autoindex off;\n"
            f"        sendfile on;\n"
            f"        tcp_nopush on;\n"
            f"{cache_r}\n"
            f"    }}"
        )

    for idx, vr in enumerate(video_roots):
        if not os.path.isdir(vr):
            warnings.append(f"视频目录不存在：{vr}")
        seg = "video" if idx == 0 else f"video-{idx}"
        v_cache_p = (
            f'    expires {max_age}s;\n    add_header Cache-Control "public, max-age={max_age}";'
            if max_age > 0
            else '    add_header Cache-Control "no-cache";'
        )
        v_cache_r = (
            f'        expires {max_age}s;\n        add_header Cache-Control "public, max-age={max_age}";'
            if max_age > 0
            else '        add_header Cache-Control "no-cache";'
        )
        media_blocks_prefixed.append(
            f"location {web_prefix}/{seg}/ {{\n"
            f"    alias {vr}/;\n"
            f"    autoindex off;\n"
            f"    sendfile on;\n"
            f"    tcp_nopush on;\n"
            f"{v_cache_p}\n"
            f"}}"
        )
        media_blocks_root.append(
            f"    location /{seg}/ {{\n"
            f"        alias {vr}/;\n"
            f"        autoindex off;\n"
            f"        sendfile on;\n"
            f"        tcp_nopush on;\n"
            f"{v_cache_r}\n"
            f"    }}"
        )

    snippet_txt = f"""location = {web_prefix}/ {{
    proxy_pass http://127.0.0.1:61210/photos.txt$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/photos.txt {{
    proxy_pass http://127.0.0.1:61210/photos.txt$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/health {{
    proxy_pass http://127.0.0.1:61210/health;
}}

location = {web_prefix}/meta {{
    proxy_pass http://127.0.0.1:61210/meta$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/cities {{
    proxy_pass http://127.0.0.1:61210/cities$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/feed {{
    proxy_pass http://127.0.0.1:61210/feed$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/stories {{
    proxy_pass http://127.0.0.1:61210/stories$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/timeline {{
    proxy_pass http://127.0.0.1:61210/timeline$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/state {{
    proxy_pass http://127.0.0.1:61210/state$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/upload {{
    client_max_body_size 32M;
    proxy_pass http://127.0.0.1:61210/upload$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/bgm {{
    proxy_pass http://127.0.0.1:61210/bgm$is_args$args;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location {web_prefix}/bgm/ {{
    proxy_pass http://127.0.0.1:61210;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location {web_prefix}/thumb/ {{
    proxy_pass http://127.0.0.1:61210;
    proxy_set_header Host $http_host;
}}

location {web_prefix}/motion/ {{
    proxy_pass http://127.0.0.1:61210;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display {{
    return 301 {web_prefix}/display/;
}}

location = {web_prefix}/display/ {{
    proxy_pass http://127.0.0.1:61210/display;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = {web_prefix}/display/display_modals.js {{
    proxy_pass http://127.0.0.1:61210/display/display_modals.js;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/display_extras.js {{
    proxy_pass http://127.0.0.1:61210/display/display_extras.js;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/status {{
    proxy_pass http://127.0.0.1:61210/display/status;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/weather {{
    proxy_pass http://127.0.0.1:61210/display/weather$is_args$args;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/report {{
    proxy_pass http://127.0.0.1:61210/display/report$is_args$args;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/config {{
    proxy_pass http://127.0.0.1:61210/display/config$is_args$args;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/clients {{
    proxy_pass http://127.0.0.1:61210/display/clients$is_args$args;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/targets {{
    proxy_pass http://127.0.0.1:61210/display/targets$is_args$args;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/clients/apply {{
    proxy_pass http://127.0.0.1:61210/display/clients/apply$is_args$args;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/clients/command {{
    proxy_pass http://127.0.0.1:61210/display/clients/command$is_args$args;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/clients/screenshot {{
    proxy_pass http://127.0.0.1:61210/display/clients/screenshot$is_args$args;
    proxy_set_header Host $http_host;
}}

location {web_prefix}/display/security/ {{
    proxy_pass http://127.0.0.1:61210/display/security/;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/manifest.json {{
    proxy_pass http://127.0.0.1:61210/manifest.json;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/sw.js {{
    proxy_pass http://127.0.0.1:61210/sw.js;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/display/devices {{
    return 301 {web_prefix}/display/devices/;
}}

location {web_prefix}/updates/ {{
    proxy_pass http://127.0.0.1:61210/updates/;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_buffering off;
}}

location {web_prefix}/upload {{
    client_max_body_size 32M;
    proxy_pass http://127.0.0.1:61210/upload;
    proxy_set_header Host $http_host;
}}

location {web_prefix}/eink {{
    proxy_pass http://127.0.0.1:61210/eink;
    proxy_set_header Host $http_host;
}}

location {web_prefix}/remote {{
    proxy_pass http://127.0.0.1:61210/remote;
    proxy_set_header Host $http_host;
}}

location {web_prefix}/studio {{
    proxy_pass http://127.0.0.1:61210/studio;
    proxy_set_header Host $http_host;
}}

location {web_prefix}/media/transcode {{
    proxy_pass http://127.0.0.1:61210/media/transcode;
    proxy_set_header Host $http_host;
    proxy_buffering off;
}}

location = {web_prefix}/display/devices/ {{
    proxy_pass http://127.0.0.1:61210/display/devices/;
    proxy_set_header Host $http_host;
}}

location {web_prefix}/display/hub/ {{
    proxy_pass http://127.0.0.1:61210;
    proxy_set_header Host $http_host;
}}

location = {web_prefix}/lite {{
    return 301 {web_prefix}/lite/;
}}

location = {web_prefix}/lite/ {{
    proxy_pass http://127.0.0.1:61210/lite;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix {web_prefix};
}}

location = /framepad-lite {{
    return 301 /framepad-lite/;
}}

location = /framepad-lite/ {{
    proxy_pass http://127.0.0.1:61210/lite;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix /framepad-lite;
}}

location /framepad-lite/ {{
    proxy_pass http://127.0.0.1:61210/;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix /framepad-lite;
}}

location = /framepad-display {{
    return 301 /framepad-display/;
}}

location = /framepad-display/ {{
    proxy_pass http://127.0.0.1:61210/display;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix /framepad-display;
}}

location /framepad-display/ {{
    proxy_pass http://127.0.0.1:61210/;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix /framepad-display;
}}

location = /framepad-admin {{
    return 301 /framepad-admin/;
}}

location /framepad-admin/ {{
    proxy_pass http://127.0.0.1:61211/;
    proxy_set_header Host $http_host;
    proxy_set_header X-Forwarded-Host $http_host;
    proxy_set_header X-Forwarded-For $remote_addr;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Prefix /framepad-admin;
}}

{chr(10).join(media_blocks_prefixed)}
"""

    site_txt = f"""server {{
    listen {photo_port};
    listen [::]:{photo_port};
    server_name _;
    charset utf-8;

    location = / {{
        proxy_pass http://127.0.0.1:61210/photos.txt$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /photos.txt {{
        proxy_pass http://127.0.0.1:61210/photos.txt$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /health {{
        proxy_pass http://127.0.0.1:61210/health;
    }}

    location = /meta {{
        proxy_pass http://127.0.0.1:61210/meta$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /cities {{
        proxy_pass http://127.0.0.1:61210/cities$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /feed {{
        proxy_pass http://127.0.0.1:61210/feed$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /stories {{
        proxy_pass http://127.0.0.1:61210/stories$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /timeline {{
        proxy_pass http://127.0.0.1:61210/timeline$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /state {{
        proxy_pass http://127.0.0.1:61210/state$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /upload {{
        client_max_body_size 32M;
        proxy_pass http://127.0.0.1:61210/upload$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /bgm {{
        proxy_pass http://127.0.0.1:61210/bgm$is_args$args;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location /bgm/ {{
        proxy_pass http://127.0.0.1:61210;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location /thumb/ {{
        proxy_pass http://127.0.0.1:61210;
        proxy_set_header Host $http_host;
    }}

    location /motion/ {{
        proxy_pass http://127.0.0.1:61210;
        proxy_set_header Host $http_host;
    }}

    location = /display {{
        return 301 /display/;
    }}

    location = /display/ {{
        proxy_pass http://127.0.0.1:61210/display;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /display/display_modals.js {{
        proxy_pass http://127.0.0.1:61210/display/display_modals.js;
        proxy_set_header Host $http_host;
    }}

    location = /display/display_extras.js {{
        proxy_pass http://127.0.0.1:61210/display/display_extras.js;
        proxy_set_header Host $http_host;
    }}

    location /api/fleet/ {{
        proxy_pass http://127.0.0.1:61211/api/fleet/;
        proxy_set_header Host $http_host;
    }}

    location = /display/status {{
        proxy_pass http://127.0.0.1:61210/display/status;
        proxy_set_header Host $http_host;
    }}

    location = /display/weather {{
        proxy_pass http://127.0.0.1:61210/display/weather$is_args$args;
        proxy_set_header Host $http_host;
    }}

    location = /display/report {{
        proxy_pass http://127.0.0.1:61210/display/report$is_args$args;
        proxy_set_header Host $http_host;
    }}

    location = /display/config {{
        proxy_pass http://127.0.0.1:61210/display/config$is_args$args;
        proxy_set_header Host $http_host;
    }}

    location = /display/clients {{
        proxy_pass http://127.0.0.1:61210/display/clients$is_args$args;
        proxy_set_header Host $http_host;
    }}

    location = /display/targets {{
        proxy_pass http://127.0.0.1:61210/display/targets$is_args$args;
        proxy_set_header Host $http_host;
    }}

    location = /display/clients/apply {{
        proxy_pass http://127.0.0.1:61210/display/clients/apply$is_args$args;
        proxy_set_header Host $http_host;
    }}

    location = /display/clients/command {{
        proxy_pass http://127.0.0.1:61210/display/clients/command$is_args$args;
        proxy_set_header Host $http_host;
    }}

    location = /display/clients/screenshot {{
        proxy_pass http://127.0.0.1:61210/display/clients/screenshot$is_args$args;
        proxy_set_header Host $http_host;
    }}

    location /display/security/ {{
        proxy_pass http://127.0.0.1:61210/display/security/;
        proxy_set_header Host $http_host;
    }}

    location = /manifest.json {{
        proxy_pass http://127.0.0.1:61210/manifest.json;
        proxy_set_header Host $http_host;
    }}

    location = /sw.js {{
        proxy_pass http://127.0.0.1:61210/sw.js;
        proxy_set_header Host $http_host;
    }}

    location = /display/devices {{
        return 301 /display/devices/;
    }}

    location /updates/ {{
        proxy_pass http://127.0.0.1:61210/updates/;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_buffering off;
    }}

    location /upload/ {{
        client_max_body_size 32M;
        proxy_pass http://127.0.0.1:61210/upload/;
        proxy_set_header Host $http_host;
    }}

    location /eink/ {{
        proxy_pass http://127.0.0.1:61210/eink/;
        proxy_set_header Host $http_host;
    }}

    location /remote/ {{
        proxy_pass http://127.0.0.1:61210/remote/;
        proxy_set_header Host $http_host;
    }}

    location /studio/ {{
        proxy_pass http://127.0.0.1:61210/studio/;
        proxy_set_header Host $http_host;
    }}

    location /media/transcode {{
        proxy_pass http://127.0.0.1:61210/media/transcode;
        proxy_set_header Host $http_host;
        proxy_buffering off;
    }}

    location = /display/devices/ {{
        proxy_pass http://127.0.0.1:61210/display/devices/;
        proxy_set_header Host $http_host;
    }}

    location /display/hub/ {{
        proxy_pass http://127.0.0.1:61210;
        proxy_set_header Host $http_host;
    }}

    location = /lite {{
        return 301 /lite/;
    }}

    location = /lite/ {{
        proxy_pass http://127.0.0.1:61210/lite;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix "";
    }}

    location = /lite/weather {{
        proxy_pass http://127.0.0.1:61210/display/weather$is_args$args;
        proxy_set_header Host $http_host;
    }}

    location = /admin {{
        return 301 /admin/;
    }}

    location /admin/ {{
        proxy_pass http://127.0.0.1:61211/;
        proxy_set_header Host $http_host;
        proxy_set_header X-Forwarded-Host $http_host;
        proxy_set_header X-Forwarded-For $remote_addr;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Prefix /admin;
    }}

{chr(10).join(media_blocks_root)}
}}
"""

    old_kb = open(kodbox_path, "rb").read() if os.path.exists(kodbox_path) else None

    with open(snippet_path, "w", encoding="utf-8") as f:
        f.write(snippet_txt)
    with open(site_path, "w", encoding="utf-8") as f:
        f.write(site_txt)

    if old_kb is not None and b"framepad-photo-locations.conf" not in old_kb:
        kb2 = old_kb.replace(b"    location / {", b"    include /etc/nginx/snippets/framepad-photo-locations.conf;\n\n    location / {")
        open(kodbox_path, "wb").write(kb2)

    rc, _, err = run_cmd(["nginx", "-t"])
    if rc != 0:
        if old_snippet is not None:
            open(snippet_path, "wb").write(old_snippet)
        elif os.path.exists(snippet_path):
            os.remove(snippet_path)
        if old_site is not None:
            open(site_path, "wb").write(old_site)
        elif os.path.exists(site_path):
            os.remove(site_path)
        if old_kb is not None:
            open(kodbox_path, "wb").write(old_kb)
        raise RuntimeError(f"nginx 配置校验失败，已回滚：{err}")
    rc_rel, _, err_rel = run_cmd(["systemctl", "reload", "nginx"])
    if rc_rel != 0:
        warnings.append(f"nginx reload 失败: {err_rel}")
    return warnings


def _format_scan_calendar(scan_hours: int) -> str:
    h = max(1, min(168, int(scan_hours or 2)))
    if h <= 23:
        return f"*-*-* 00/{h}:05:00"
    if h == 24:
        return "*-*-* 03:05:00"
    if h >= 168:
        return "weekly"
    d = max(2, min(6, round(h / 24)))
    return f"*-*-01/{d} 03:05:00"


def apply_timer_and_glances(old_cfg: dict, new_cfg: dict) -> list[str]:
    warnings = []
    scan_hours = max(1, int(new_cfg["photo"].get("scan_interval_hours", 2) or 2))
    old_hours = int(old_cfg["photo"].get("scan_interval_hours", 2) or 2)
    cal_spec = _format_scan_calendar(scan_hours)
    if scan_hours != old_hours or not os.path.exists("/etc/systemd/system/framepad-photo-scan.timer.d/override.conf"):
        os.makedirs("/etc/systemd/system/framepad-photo-scan.timer.d", exist_ok=True)
        with open("/etc/systemd/system/framepad-photo-scan.timer.d/override.conf", "w", encoding="utf-8") as f:
            f.write(f"[Timer]\nOnCalendar=\nOnCalendar={cal_spec}\n")
        run_cmd(["systemctl", "daemon-reload"])
        run_cmd(["systemctl", "restart", "framepad-photo-scan.timer"])

    snmp_port = int(new_cfg["snmp"].get("listen_port", 61208) or 61208)
    old_snmp_port = int(old_cfg["snmp"].get("listen_port", 61208) or 61208)
    if snmp_port != old_snmp_port:
        run_cmd(["systemctl", "restart", "framepad-nas-snmp.service"])

    lg = new_cfg.get("local_glances", {})
    lg_enabled = bool(lg.get("enabled", False))
    lg_port = int(lg.get("port", 61212) or 61212)
    photo_port = int(new_cfg["photo"].get("listen_port", 61209) or 61209)

    if lg_enabled and lg_port in (snmp_port, photo_port, 61210, 61211, 80, 443):
        warnings.append(f"本机 Glances 端口 {lg_port} 与其他服务冲突，未自动启动 Glances")
        return warnings

    if not unit_exists("glances.service"):
        if lg_enabled:
            warnings.append("系统未安装 glances.service，请先安装 glances 软件包后再启用本机监控")
        return warnings

    if os.path.exists("/etc/glances/glances.conf"):
        raw_allow = str(lg.get("allow_fs", "nfs,nfs4,cifs") or "nfs,nfs4,cifs")
        allow_fs = raw_allow.replace("\r", "").replace("\n", "").strip()
        gconf = open("/etc/glances/glances.conf", "r", encoding="utf-8").read()
        # Restrict allow= replacement to the [fs] section when present
        def _replace_fs_allow(text: str) -> str:
            sec_m = re.search(r"(?ms)(^\[fs\][^\[]*)", text)
            if sec_m:
                sec = sec_m.group(1)
                sec2 = re.sub(r"(?m)^allow=.*$", lambda _: f"allow={allow_fs}", sec, count=1)
                return text[:sec_m.start(1)] + sec2 + text[sec_m.end(1):]
            return re.sub(r"(?m)^allow=.*$", lambda _: f"allow={allow_fs}", text, count=1)
        gconf2 = _replace_fs_allow(gconf)
        if gconf2 != gconf:
            open("/etc/glances/glances.conf", "w", encoding="utf-8").write(gconf2)

    os.makedirs("/etc/systemd/system/glances.service.d", exist_ok=True)
    web_flag = " --disable-webui" if lg.get("disable_webui", True) else ""
    with open("/etc/systemd/system/glances.service.d/override.conf", "w", encoding="utf-8") as f:
        f.write(
            f"[Service]\nExecStart=\n"
            f"ExecStart=/usr/bin/glances -w{web_flag} -B 0.0.0.0 -p {lg_port}\n"
            f"Restart=always\nRestartSec=3\n"
        )
    run_cmd(["systemctl", "daemon-reload"])
    if lg_enabled:
        run_cmd(["systemctl", "enable", "--now", "glances.service"])
        run_cmd(["systemctl", "restart", "glances.service"])
    else:
        run_cmd(["systemctl", "disable", "--now", "glances.service"])
    return warnings


def trigger_photo_scan_async() -> bool:
    if not SCAN_LOCK.acquire(blocking=False):
        return False
    if SCAN_STATE["running"]:
        SCAN_LOCK.release()
        return False
    SCAN_STATE["running"] = True
    SCAN_STATE["last_error"] = ""

    def _worker():
        try:
            _photo_mod.scan_catalog()
        except Exception as exc:
            SCAN_STATE["last_error"] = str(exc)
        finally:
            SCAN_STATE["running"] = False
            SCAN_LOCK.release()

    threading.Thread(target=_worker, daemon=True).start()
    return True


class AdminHandler(BaseHTTPRequestHandler):
    def log_message(self, format: str, *args) -> None:
        return

    def _check_auth(self) -> bool:
        cfg = ensure_config().get("admin", {})
        if not cfg.get("auth_enabled") or not cfg.get("password"):
            return True
        auth = self.headers.get("Authorization", "")
        if auth.startswith("Basic "):
            try:
                decoded = base64.b64decode(auth[6:]).decode("utf-8")
                user, pw = decoded.split(":", 1)
                exp_user = str(cfg.get("username", "admin") or "admin")
                exp_pw = str(cfg.get("password") or "")
                if (
                    hmac.compare_digest(user.encode("utf-8"), exp_user.encode("utf-8"))
                    and hmac.compare_digest(pw.encode("utf-8"), exp_pw.encode("utf-8"))
                ):
                    return True
            except Exception:
                pass
        self.send_response(401)
        self.send_header("WWW-Authenticate", 'Basic realm="FramePad Server Admin"')
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.end_headers()
        self.wfile.write(b"Unauthorized")
        return False

    def _write_sec_headers(self) -> None:
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("X-Frame-Options", "SAMEORIGIN")
        self.send_header("Referrer-Policy", "no-referrer")

    def _send_json(self, payload: dict | list, status: int = 200) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self._write_sec_headers()
        self.end_headers()
        try:
            self.wfile.write(body)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def _read_json(self, max_bytes: int = 2 * 1024 * 1024) -> dict:
        try:
            length = int(self.headers.get("Content-Length", "0") or 0)
        except ValueError as exc:
            raise ValueError("invalid Content-Length") from exc
        if length <= 0 or length > max_bytes:
            raise ValueError("request body empty or exceeds limit")
        raw = self.rfile.read(length)
        return json.loads(raw.decode("utf-8"))

    def _check_sync_or_admin_auth(self) -> bool:
        if _device_mod.has_sync_token():
            tok = self.headers.get("X-FramePad-Sync-Token", "")
            if not _device_mod.verify_sync_token(tok):
                self._send_json({"ok": False, "error": "invalid sync token"}, 403)
                return False
            return True
        return self._check_auth()

    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path
        qs = parse_qs(parsed.query)

        # Tablet-facing endpoints authenticate with optional sync_token instead of interactive Basic Auth prompt
        if path in ("/api/device/profiles", "/api/device/config"):
            if not self._check_sync_or_admin_auth():
                return
            if path == "/api/device/profiles":
                self._send_json({"ok": True, "profiles": _device_mod.list_profile_summaries()})
                return
            dev_id = qs.get("device_id", [""])[0]
            data = _device_mod.get_device_config_for_tablet(dev_id)
            if data is None:
                self._send_json({"ok": False, "error": "unknown device profile"}, 404)
            else:
                self._send_json({"ok": True, **data})
            return

        if path.startswith("/floorplan/"):
            fname = os.path.basename(path[len("/floorplan/"):])
            if not SAFE_FP_NAME_RE.match(fname):
                self.send_response(404)
                self.end_headers()
                return
            fpath = os.path.join(FLOORPLAN_DIR, fname)
            if not os.path.isfile(fpath):
                self.send_response(404)
                self.end_headers()
                return
            ext = os.path.splitext(fname)[1].lower()
            with open(fpath, "rb") as f:
                data = f.read()
            self.send_response(200)
            self.send_header("Content-Type", FP_MIME_MAP.get(ext, "application/octet-stream"))
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", "public, max-age=3600")
            self._write_sec_headers()
            self.end_headers()
            self.wfile.write(data)
            return

        if not self._check_auth():
            return

        if path in ("/", "/index.html"):
            with open(STATIC_INDEX, "rb") as f:
                data = f.read()
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", "no-store")
            self._write_sec_headers()
            self.end_headers()
            self.wfile.write(data)
            return

        if path == "/api/overview":
            cfg = ensure_config()
            snmp_port = int(cfg["snmp"].get("listen_port", 61208) or 61208)
            services = [get_unit_status(u) for u in MANAGED_UNITS]
            snmp_summary = fetch_local_json(snmp_port, "/api/4/summary")
            self._send_json({
                "ok": True,
                "config": cfg,
                "host": get_host_stats(cfg),
                "services": services,
                "snmp_summary": snmp_summary,
                "photo_meta": get_photo_meta(),
            })
            return

        if path == "/api/config":
            self._send_json({"ok": True, "config": ensure_config()})
            return

        if path == "/api/probe-json":
            cfg = ensure_config()
            snmp_port = int(cfg["snmp"].get("listen_port", 61208) or 61208)
            ep = qs.get("endpoint", ["summary"])[0]
            if ep not in ("summary", "quicklook", "sensors", "fs", "network"):
                self._send_json({"ok": False, "error": "invalid endpoint"}, 400)
                return
            data = fetch_local_json(snmp_port, f"/api/4/{ep}")
            self._send_json({"ok": data is not None, "endpoint": f"/api/4/{ep}", "data": data})
            return

        if path == "/api/photos/sample":
            cfg = ensure_config()
            try:
                count = max(1, min(12, int(qs.get("count", ["8"])[0] or 8)))
            except ValueError:
                count = 8
            prefix = "/" + str(cfg["photo"].get("web_prefix", "/framepad-photos")).strip("/")
            host_hdr = self.headers.get("X-Forwarded-Host") or self.headers.get("Host") or socket.gethostname()
            proto = self.headers.get("X-Forwarded-Proto") or "http"
            via_prefix = self.headers.get("X-Forwarded-Prefix", "")
            req_prefix = "" if via_prefix == "/admin" else prefix
            try:
                with urllib.request.urlopen(f"http://127.0.0.1:61210/photos.txt?limit={count}&video=0", timeout=3) as resp:
                    lines = [ln.strip() for ln in resp.read().decode("utf-8").splitlines() if ln.strip()]
                urls = []
                for ln in lines:
                    p = urlparse(ln).path
                    urls.append(f"{proto}://{host_hdr}{req_prefix}{p}")
                self._send_json({"ok": True, "urls": urls})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc), "urls": []})
            return

        if path == "/api/photos/state":
            cfg = ensure_config()
            prefix = "/" + str(cfg["photo"].get("web_prefix", "/framepad-photos")).strip("/")
            host_hdr = self.headers.get("X-Forwarded-Host") or self.headers.get("Host") or socket.gethostname()
            proto = self.headers.get("X-Forwarded-Proto") or "http"
            via_prefix = self.headers.get("X-Forwarded-Prefix", "")
            req_prefix = "" if via_prefix == "/admin" else prefix
            try:
                req = urllib.request.Request(
                    "http://127.0.0.1:61210/state",
                    headers={"X-Forwarded-Host": host_hdr, "X-Forwarded-Proto": proto, "X-Forwarded-Prefix": req_prefix},
                )
                with urllib.request.urlopen(req, timeout=4) as resp:
                    self._send_json(json.loads(resp.read().decode("utf-8")))
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/devices":
            self._send_json({"ok": True, **_device_mod.list_all_devices(), "snapshots": _device_mod.list_snapshots()})
            return

        if path == "/api/devices/snapshots":
            self._send_json({"ok": True, "snapshots": _device_mod.list_snapshots()})
            return

        if path == "/api/devices/export":
            self._send_json(_device_mod.export_bundle())
            return

        if path == "/api/floorplan/assets":
            os.makedirs(FLOORPLAN_DIR, exist_ok=True)
            assets = []
            for fn in sorted(os.listdir(FLOORPLAN_DIR)):
                fp = os.path.join(FLOORPLAN_DIR, fn)
                if os.path.isfile(fp) and SAFE_FP_NAME_RE.match(fn):
                    st = os.stat(fp)
                    assets.append({
                        "name": fn,
                        "size": st.st_size,
                        "mtime": int(st.st_mtime),
                        "url_path": f"/floorplan/{fn}",
                    })
            self._send_json({"ok": True, "assets": assets})
            return

        if path == "/api/haos/introspect":
            try:
                com = _device_mod.list_all_devices().get("common_config", {})
                haos_base = str(com.get("haosBaseUrl") or "").strip().rstrip("/")
                haos_tok = str(com.get("haosToken") or "").strip()
                if not haos_base or not haos_tok:
                    self._send_json({"ok": False, "error": "公共模板尚未配置 haosBaseUrl / haosToken"}, 400)
                    return
                if not haos_base.startswith(("http://", "https://")):
                    haos_base = "http://" + haos_base
                hdrs = {"Authorization": f"Bearer {haos_tok}"}
                req_st = urllib.request.Request(f"{haos_base}/api/states", headers=hdrs)
                req_sv = urllib.request.Request(f"{haos_base}/api/services", headers=hdrs)
                with urllib.request.urlopen(req_st, timeout=10) as r1:
                    states = json.loads(r1.read(16 * 1024 * 1024).decode("utf-8"))
                with urllib.request.urlopen(req_sv, timeout=10) as r2:
                    svcs = json.loads(r2.read(8 * 1024 * 1024).decode("utf-8"))
                if not isinstance(states, list) or not isinstance(svcs, list):
                    raise ValueError("HAOS 返回格式异常")
                domains_cnt = {}
                for st in states:
                    if isinstance(st, dict):
                        dom = str(st.get("entity_id", "")).split(".", 1)[0]
                        domains_cnt[dom] = domains_cnt.get(dom, 0) + 1
                svc_summary = {
                    s.get("domain", ""): sorted(list((s.get("services") or {}).keys()))
                    for s in svcs
                    if isinstance(s, dict) and s.get("domain")
                }
                self._send_json({
                    "ok": True,
                    "entity_count": len(states),
                    "domain_counts": dict(sorted(domains_cnt.items(), key=lambda x: -x[1])),
                    "service_domain_count": len(svc_summary),
                    "services": svc_summary,
                })
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/update/status":
            if _updater_mod is None:
                self._send_json({"ok": False, "error": "self_updater module missing"}, 501)
                return
            self._send_json(_updater_mod.get_update_status())
            return

        if path == "/api/update/mirror/status":
            if _updater_mod is None:
                self._send_json({"ok": False, "error": "self_updater module missing"}, 501)
                return
            self._send_json(_updater_mod.get_mirror_status())
            return

        if path == "/api/fleet/overview":
            srv_ver = _updater_mod.get_local_version() if _updater_mod else "0.5.14"
            devices_out = []
            try:
                dm = _device_mod.list_all_devices()
                for dv in (dm.get("devices") or []):
                    hb = dv.get("last_heartbeat") or {}
                    devices_out.append({
                        "kind": "android",
                        "id": dv.get("id"),
                        "name": dv.get("name"),
                        "room": dv.get("room"),
                        "version": hb.get("app_version") or "-",
                        "online": bool(dv.get("online")),
                        "ip": hb.get("ip") or "",
                        "last_seen": int(hb.get("at") or 0),
                    })
                # Read live Win PC Agent status via display_hub WebSocket probe
                try:
                    from services import display_hub as _dh
                    _pc = _dh.get_pc_status()
                    if _pc and _pc.get("ok"):
                        _m = _pc.get("metrics") or _pc
                        _host = str(_pc.get("host") or _m.get("host") or "10.1.1.19")
                        _name = str(_m.get("hostname") or _host)
                        _on = bool(_pc.get("online"))
                        devices_out.append({
                            "kind": "pc-agent",
                            "id": f"pc-{_host}",
                            "name": f"Win PC ({_name})",
                            "room": "桌面",
                            "version": str(_m.get("version") or "agent"),
                            "online": _on,
                            "ip": _host,
                            "last_seen": int(time.time()) if _on else 0,
                        })
                except Exception:
                    pass
            except Exception:
                pass
            try:
                cpath = os.path.join(CACHE_DIR, "display_clients.json")
                if os.path.isfile(cpath):
                    dc = json.load(open(cpath, "r", encoding="utf-8")) or {}
                    now_ts = time.time()
                    for cid, ent in sorted(dc.items()):
                        rep = ent.get("reported") or {}
                        des = ent.get("desired") or {}
                        upd = int(ent.get("updated_at") or 0)
                        devices_out.append({
                            "kind": "kiosk",
                            "id": cid,
                            "name": cid,
                            "room": des.get("room") or "",
                            "version": rep.get("agent_version") or "legacy",
                            "online": (now_ts - upd) < 90 if upd else False,
                            "ip": rep.get("soc") or "",
                            "last_seen": upd,
                            "scene": des.get("scene_preset") or des.get("mode") or "lite",
                        })
            except Exception:
                pass
            self._send_json({"ok": True, "server_version": srv_ver, "fleet": devices_out})
            return

        if path == "/api/ai/config":
            from services import photo_ai_curator as _ac
            self._send_json(_ac.get_ai_hw_status())
            return

        if path == "/api/alerts/config":
            cfg = ensure_config()
            al = dict(cfg.get("alerts") or {})
            wh = dict(al.get("webhooks") or {})
            sec = dict(cfg.get("security") or {})
            ent = dict(cfg.get("entrance") or {})
            pp = dict(cfg.get("presence_policy") or {})
            bk = dict(cfg.get("backup") or {})
            obk = dict(cfg.get("offsite_backup") or {})
            # Never expose raw secrets; report presence flags
            self._send_json({
                "ok": True,
                "alerts": {
                    "enabled": bool(al.get("enabled", True)),
                    "cooldown_min": int(al.get("cooldown_min", 20) or 20),
                    "cpu_temp_warn_c": int(al.get("cpu_temp_warn_c", 75) or 75),
                    "disk_temp_warn_c": int(al.get("disk_temp_warn_c", 55) or 55),
                    "disk_usage_warn_pct": int(al.get("disk_usage_warn_pct", 88) or 88),
                    "high_power_warn_w": int(al.get("high_power_warn_w", 3200) or 3200),
                    "ac_on_hours_warn": float(al.get("ac_on_hours_warn", 3.0) or 3.0),
                    "speak_enabled": bool(al.get("speak_enabled", False)),
                    "speaker_entity_id": str(al.get("speaker_entity_id") or ""),
                    "doorbell_entity_id": str(al.get("doorbell_entity_id") or ""),
                    "doorbell_camera_entity_id": str(al.get("doorbell_camera_entity_id") or ""),
                    "webhooks_set": {k: bool(str(v or "").strip()) for k, v in wh.items()},
                },
                "security": {
                    "display_pin_set": bool(str(sec.get("display_pin") or "").strip()),
                    "guest_token_set": bool(str(sec.get("guest_token") or "").strip()),
                    "lan_bypass": bool(sec.get("lan_bypass", True)),
                },
                "entrance": {
                    "amap_key_set": bool(str(ent.get("amap_key") or "").strip()),
                    "origin_lnglat": str(ent.get("origin_lnglat") or ""),
                    "dest_lnglat": str(ent.get("dest_lnglat") or ""),
                    "origin_label": str(ent.get("origin_label") or "家"),
                    "dest_label": str(ent.get("dest_label") or "公司"),
                    "commute_mode": str(ent.get("commute_mode") or "driving"),
                },
                "presence_policy": {
                    "enabled": bool(pp.get("enabled", False)),
                    "presence_entity_id": str(pp.get("presence_entity_id") or ""),
                    "lux_entity_id": str(pp.get("lux_entity_id") or ""),
                    "idle_minutes": int(pp.get("idle_minutes", 15) or 15),
                },
                "backup": {
                    "rclone_remote": str(bk.get("rclone_remote") or ""),
                    "offsite_target": str(obk.get("target") or ""),
                },
            })
            return

        if path == "/api/admin/health-summary":
            try:
                from services import smart_hub as _sh, video_transcoder as _vt, vision_and_ops_hub as _vo
                trans = _vt.get_transcoder_status()
                sh_h = _sh.get_smart_health()
                alerts = _sh.list_alerts(limit=30).get("alerts") or []
                dg = _vo.generate_weekly_digest(push=False)
                self._send_json({
                    "ok": True,
                    "transcoder": trans,
                    "health": sh_h,
                    "active_alert_count": len(alerts),
                    "digest": dg,
                })
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/admin/haos-entities":
            try:
                from services import display_hub as _dh
                seen = set()
                items = []
                def _push(eid, name="", state=""):
                    e = str(eid or "").strip()
                    if not e or e in seen or "." not in e:
                        return
                    seen.add(e)
                    items.append({
                        "entity_id": e,
                        "name": str(name or e)[:60],
                        "domain": e.split(".", 1)[0],
                        "state": str(state or "")[:32],
                    })
                # 1. Try direct HAOS /api/states for full list including sensors/binary_sensors/weather
                try:
                    raw_cfg = ensure_config()
                    ha_url = str((_dh._load_merged_config().get("haosBaseUrl") or raw_cfg.get("haos", {}).get("base_url") or "")).rstrip("/")
                    ha_tok = str((_dh._load_merged_config().get("haosToken") or raw_cfg.get("haos", {}).get("token") or "")).strip()
                    if ha_url and ha_tok:
                        rq = urllib.request.Request(f"{ha_url}/api/states", headers={"Authorization": f"Bearer {ha_tok}"})
                        with urllib.request.urlopen(rq, timeout=5.0) as rr:
                            arr = json.loads(rr.read().decode("utf-8"))
                            if isinstance(arr, list):
                                for s in arr:
                                    _push(s.get("entity_id"), (s.get("attributes") or {}).get("friendly_name"), s.get("state"))
                except Exception:
                    pass
                # 2. Fallback / supplement from display_hub overview categories
                ov = _dh.get_haos_overview() or {}
                for cat in ("lights", "switches", "climates", "fans", "media_players", "appliances", "speakers", "cameras", "scenes"):
                    for s in (ov.get(cat) or []):
                        if isinstance(s, dict):
                            _push(s.get("entity_id"), s.get("name"), s.get("state"))
                items.sort(key=lambda x: (x["domain"], x["name"]))
                self._send_json({"ok": True, "count": len(items), "entities": items})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/admin/alerts":
            try:
                from services import smart_hub as _sh
                self._send_json(_sh.list_alerts(limit=50))
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/admin/auto-rules":
            try:
                from services import smart_hub as _sh
                self._send_json({"ok": True, "rules": _sh.list_auto_rules()})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/admin/export-config":
            try:
                cfg = ensure_config()
                include_secrets = qs.get("include_secrets", ["0"])[0] == "1"
                if not include_secrets:
                    import copy
                    cfg = copy.deepcopy(cfg)
                    def _redact(obj):
                        if isinstance(obj, dict):
                            for k, v in list(obj.items()):
                                kl = k.lower()
                                if isinstance(v, (dict, list)):
                                    _redact(v)
                                elif v and any(s in kl for s in ("password", "token", "secret", "sendkey", "serverchan_key", "bark_url", "wecom_webhook", "amap_key", "display_pin", "auth_pass", "priv_pass", "community")):
                                    obj[k] = "***"
                        elif isinstance(obj, list):
                            for it in obj:
                                _redact(it)
                    _redact(cfg)
                body = json.dumps(cfg, ensure_ascii=False, indent=2).encode("utf-8")
                self.send_response(200)
                self.send_header("Content-Type", "application/json; charset=utf-8")
                fname = "framepad-server-config.json" if include_secrets else "framepad-server-config-redacted.json"
                self.send_header("Content-Disposition", f'attachment; filename="{fname}"')
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                try:
                    self.wfile.write(body)
                except (BrokenPipeError, ConnectionResetError):
                    pass
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/logs":
            unit = qs.get("unit", ["framepad-nas-snmp.service"])[0]
            if unit not in MANAGED_UNITS and unit != "framepad-admin.service":
                self._send_json({"ok": False, "error": "unknown unit"}, 400)
                return
            try:
                lines = max(10, min(200, int(qs.get("lines", ["60"])[0] or 60)))
            except ValueError:
                lines = 60
            rc, out, err = run_cmd(["journalctl", "-u", unit, "-n", str(lines), "--no-pager"])
            self._send_json({"ok": rc == 0, "unit": unit, "logs": out or err})
            return

        self.send_response(404)
        self.end_headers()

    def do_POST(self) -> None:
        path = urlparse(self.path).path

        # Tablet-facing sync endpoints
        if path in ("/api/device/heartbeat", "/api/device/upload"):
            if not self._check_sync_or_admin_auth():
                return
            try:
                body = self._read_json()
                if path == "/api/device/heartbeat":
                    fwd_ip = self.headers.get("X-Forwarded-For", "").split(",")[0].strip()
                    remote_ip = fwd_ip or self.client_address[0]
                    self._send_json(_device_mod.process_heartbeat(body, remote_ip=remote_ip))
                else:
                    dev_id = body.get("device_id") or body.get("id") or ""
                    name = body.get("name") or ""
                    room = body.get("room") or ""
                    cfg = body.get("config") or {}
                    dev = _device_mod.record_upload_from_tablet(dev_id, name, room, cfg)
                    self._send_json({"ok": True, "device": dev})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path.startswith("/floorplan/"):
            fname = os.path.basename(path[len("/floorplan/"):])
            if not SAFE_FP_NAME_RE.match(fname):
                self.send_response(404)
                self.end_headers()
                return
            fpath = os.path.join(FLOORPLAN_DIR, fname)
            if not os.path.isfile(fpath):
                self.send_response(404)
                self.end_headers()
                return
            ext = os.path.splitext(fname)[1].lower()
            with open(fpath, "rb") as f:
                data = f.read()
            self.send_response(200)
            self.send_header("Content-Type", FP_MIME_MAP.get(ext, "application/octet-stream"))
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", "public, max-age=3600")
            self._write_sec_headers()
            self.end_headers()
            self.wfile.write(data)
            return

        if not self._check_auth():
            return

        if path == "/api/config":
            try:
                with CONFIG_OP_LOCK:
                    old_cfg = ensure_config()
                    body = self._read_json()
                    new_cfg, warnings = validate_and_sanitize_config(body.get("config", body))
                    warnings.extend(render_nginx_files(new_cfg))
                    saved = save_config(new_cfg)
                    warnings.extend(apply_timer_and_glances(old_cfg, saved))
                self._send_json({"ok": True, "config": saved, "warnings": warnings})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/nas/test":
            try:
                body = self._read_json()
                node = body.get("node", body)
                cfg = ensure_config().get("snmp", {})
                timeout_sec = max(1, min(10, int(body.get("timeout_sec", cfg.get("timeout_sec", 2)) or 2)))
                retries = max(0, min(5, int(body.get("retries", cfg.get("retries", 1)) or 1)))
                t0 = time.time()
                res = _snmp_mod.poll_node(node, timeout_sec, retries)
                self._send_json({"ok": True, "elapsed_ms": int((time.time() - t0) * 1000), "result": res})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/photos/scan":
            started = trigger_photo_scan_async()
            self._send_json({
                "ok": True,
                "started": started,
                "message": "已触发后台全量扫描" if started else "扫描任务正在进行中",
            })
            return

        if path in ("/api/photos/state", "/api/photos/upload"):
            try:
                max_b = 32 * 1024 * 1024 if path.endswith("/upload") else 2 * 1024 * 1024
                body = self._read_json(max_bytes=max_b)
                target_ep = "/upload" if path.endswith("/upload") else "/state"
                req = urllib.request.Request(
                    f"http://127.0.0.1:61210{target_ep}",
                    data=json.dumps(body, ensure_ascii=False).encode("utf-8"),
                    headers={"Content-Type": "application/json; charset=utf-8"},
                    method="POST",
                )
                with urllib.request.urlopen(req, timeout=60) as resp:
                    self._send_json(json.loads(resp.read().decode("utf-8")))
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/devices/common":
            try:
                body = self._read_json()
                common_in = body.get("common_config") if "common_config" in body else None
                res = _device_mod.save_common_config(
                    common_in,
                    sync_token=body.get("sync_token"),
                    bump_devices=bool(body.get("bump_devices", True)),
                )
                push_results = _device_mod.push_devices_parallel(res.get("affected", [])) if body.get("push_all", True) else {}
                self._send_json({"ok": True, **res, "push_results": push_results})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/devices/save":
            try:
                body = self._read_json()
                dev, warnings = _device_mod.save_device_profile(body)
                push_res = _device_mod.push_effective_config_to_device(dev) if body.get("push", True) else {"pushed": False}
                self._send_json({"ok": True, "device": dev, "push_result": push_res, "warnings": warnings})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/devices/clone":
            try:
                body = self._read_json()
                dev = _device_mod.clone_device_profile(
                    body.get("src_id") or "",
                    body.get("dst_id") or "",
                    body.get("name") or "",
                    body.get("room") or "",
                )
                self._send_json({"ok": True, "device": dev})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/devices/restore":
            try:
                body = self._read_json()
                res = _device_mod.restore_snapshot(body.get("snapshot") or "")
                push_results = _device_mod.push_devices_parallel(res.get("devices", []))
                self._send_json({"ok": True, **res, "push_results": push_results})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/devices/import":
            try:
                body = self._read_json()
                res = _device_mod.import_bundle(body)
                self._send_json({"ok": True, **res})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/notes/add":
            try:
                body = self._read_json()
                note = _device_mod.add_family_note(
                    body.get("text") or "",
                    author=body.get("author") or "家人",
                    target_device=body.get("target_device") or "",
                    ttl_hours=int(body.get("ttl_hours", 24) or 0),
                )
                self._send_json({"ok": True, "note": note})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/notes/delete":
            try:
                body = self._read_json()
                ok = _device_mod.delete_family_note(body.get("id") or "")
                self._send_json({"ok": ok})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/devices/delete":
            try:
                body = self._read_json()
                ok = _device_mod.delete_device_profile(body.get("id") or body.get("device_id") or "")
                self._send_json({"ok": ok})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/devices/command":
            try:
                body = self._read_json()
                res = _device_mod.queue_or_push_command(
                    body.get("device_id") or body.get("id") or "",
                    body.get("command") or "",
                    body.get("payload") if isinstance(body.get("payload"), dict) else None,
                )
                self._send_json(res)
            except ValueError as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            except KeyError as exc:
                self._send_json({"ok": False, "error": str(exc)}, 404)
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/floorplan/upload":
            try:
                body = self._read_json(max_bytes=16 * 1024 * 1024)
                fname = os.path.basename(str(body.get("filename") or "").strip())
                if not SAFE_FP_NAME_RE.match(fname):
                    self._send_json({"ok": False, "error": "仅支持字母/数字/._-命名的 png/jpg/jpeg/webp 文件"}, 400)
                    return
                b64 = str(body.get("content_base64") or "").strip()
                if "," in b64 and b64.startswith("data:"):
                    b64 = b64.split(",", 1)[1]
                raw = base64.b64decode(b64, validate=True)
                if not raw or len(raw) > 10 * 1024 * 1024:
                    self._send_json({"ok": False, "error": "文件为空或超过 10MB 限制"}, 400)
                    return
                os.makedirs(FLOORPLAN_DIR, exist_ok=True)
                tmp = os.path.join(FLOORPLAN_DIR, f".{fname}.tmp")
                dst = os.path.join(FLOORPLAN_DIR, fname)
                with open(tmp, "wb") as f:
                    f.write(raw)
                os.replace(tmp, dst)
                self._send_json({"ok": True, "name": fname, "size": len(raw), "url_path": f"/floorplan/{fname}"})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/floorplan/delete":
            try:
                body = self._read_json()
                fname = os.path.basename(str(body.get("filename") or "").strip())
                if not SAFE_FP_NAME_RE.match(fname):
                    self._send_json({"ok": False, "error": "非法文件名"}, 400)
                    return
                dst = os.path.join(FLOORPLAN_DIR, fname)
                if os.path.isfile(dst):
                    os.remove(dst)
                self._send_json({"ok": True})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/haos/lights":
            try:
                body = self._read_json()
                com = _device_mod.list_all_devices().get("common_config", {})
                haos_base = str(body.get("haos_url") or com.get("haosBaseUrl") or "").strip().rstrip("/")
                haos_tok = str(body.get("haos_token") or com.get("haosToken") or "").strip()
                if not haos_base or not haos_tok:
                    self._send_json({"ok": False, "error": "请先在上方填入 HAOS 地址与长效 Token（或在公共模板中配置）"}, 400)
                    return
                if not haos_base.startswith(("http://", "https://")):
                    haos_base = "http://" + haos_base
                req_st = urllib.request.Request(
                    f"{haos_base}/api/states",
                    headers={"Authorization": f"Bearer {haos_tok}"},
                )
                with urllib.request.urlopen(req_st, timeout=10) as r:
                    states = json.loads(r.read(16 * 1024 * 1024).decode("utf-8"))
                if not isinstance(states, list):
                    raise ValueError("HAOS 返回格式异常")
                kw_yes = ("灯", "照明", "浴霸", "阳台", "客厅", "餐厅", "主卧", "次卧", "卧室", "厨房", "卫生间", "玄关", "走廊", "筒灯", "射灯", "灯带", "左键", "右键")
                kw_no = ("指示灯", "背光", "屏显", "屏幕", "indicator_light", "screen_display")
                items = []
                for st in states:
                    if not isinstance(st, dict):
                        continue
                    eid = str(st.get("entity_id") or "")
                    state_val = str(st.get("state") or "")
                    if state_val == "unavailable":
                        continue
                    attrs = st.get("attributes") or {}
                    fname = str(attrs.get("friendly_name") or eid)
                    low_id = eid.lower()
                    if eid.startswith("light."):
                        if any(k in low_id or k in fname for k in kw_no):
                            continue
                    elif eid.startswith("switch."):
                        if not any(k in fname for k in kw_yes) or any(k in low_id or k in fname for k in kw_no):
                            continue
                    else:
                        continue
                    items.append({"entity_id": eid, "name": fname, "state": state_val})
                items.sort(key=lambda x: (0 if x["entity_id"].startswith("light.") else 1, x["name"]))
                self._send_json({"ok": True, "lights": items})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/update/check":
            if _updater_mod is None:
                self._send_json({"ok": False, "error": "self_updater module missing"}, 501)
                return
            self._send_json(_updater_mod.check_latest_release())
            return

        if path == "/api/update/mirror/sync":
            if _updater_mod is None:
                self._send_json({"ok": False, "error": "self_updater module missing"}, 501)
                return
            started = _updater_mod.start_mirror_sync_background()
            if not started:
                self._send_json({"ok": False, "error": "已有镜像同步任务正在执行"}, 409)
                return
            self._send_json({"ok": True, "started": True})
            return

        if path == "/api/update/apply":
            if _updater_mod is None:
                self._send_json({"ok": False, "error": "self_updater module missing"}, 501)
                return
            try:
                body = self._read_json() if int(self.headers.get("Content-Length") or "0") > 0 else {}
            except Exception:
                body = {}
            latest = body.get("latest") if isinstance(body, dict) and isinstance(body.get("latest"), dict) else None
            started = _updater_mod.start_apply_background(latest=latest)
            if not started:
                self._send_json({"ok": False, "error": "已有更新任务正在执行"}, 409)
                return
            self._send_json({"ok": True, "started": True})
            return

        if path == "/api/update/config":
            try:
                body = self._read_json()
                with CONFIG_OP_LOCK:
                    cfg = ensure_config()
                    uc = dict(cfg.get("updater") or {})
                    if "auto_check" in body:
                        uc["auto_check"] = bool(body["auto_check"])
                    if "auto_apply" in body:
                        uc["auto_apply"] = bool(body["auto_apply"])
                    if "check_interval_hours" in body:
                        uc["check_interval_hours"] = max(1, min(168, int(body["check_interval_hours"] or 12)))
                    if "proxy_url" in body:
                        uc["proxy_url"] = str(body.get("proxy_url") or "").strip()[:240]
                    if "mirror_prefixes" in body:
                        raw_p = body.get("mirror_prefixes")
                        if isinstance(raw_p, str):
                            raw_p = [x.strip() for x in raw_p.splitlines() if x.strip()]
                        uc["mirror_prefixes"] = [str(x).strip()[:240] for x in (raw_p or []) if str(x).strip().startswith("https://")][:8]
                    cfg["updater"] = uc
                    saved = save_config(cfg)
                self._send_json({"ok": True, "updater": saved.get("updater")})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/ai/config":
            try:
                body = self._read_json()
                with CONFIG_OP_LOCK:
                    cfg = ensure_config()
                    ai_c = dict(cfg.get("ai") or {})
                    for k in ("opencv_enabled", "use_hw_accel", "vaapi_transcode"):
                        if k in body:
                            ai_c[k] = bool(body[k])
                    if "sface_threshold" in body:
                        ai_c["sface_threshold"] = max(0.20, min(0.75, float(body["sface_threshold"] or 0.363)))
                    cfg["ai"] = ai_c
                    save_config(cfg)
                from services import photo_ai_curator as _ac
                self._send_json(_ac.get_ai_hw_status())
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/alerts/config":
            try:
                body = self._read_json()
                with CONFIG_OP_LOCK:
                    cfg = ensure_config()
                    al = dict(cfg.get("alerts") or {})
                    wh = dict(al.get("webhooks") or {})
                    for k in ("enabled", "speak_enabled"):
                        if k in body:
                            al[k] = bool(body[k])
                    for k, lo, hi in (("cooldown_min", 1, 240), ("cpu_temp_warn_c", 45, 105), ("disk_temp_warn_c", 35, 90), ("disk_usage_warn_pct", 50, 99), ("high_power_warn_w", 500, 20000)):
                        if k in body:
                            al[k] = max(lo, min(hi, int(body[k] or lo)))
                    if "ac_on_hours_warn" in body:
                        al["ac_on_hours_warn"] = max(0.5, min(24.0, float(body["ac_on_hours_warn"] or 3.0)))
                    for k in ("speaker_entity_id", "doorbell_entity_id", "doorbell_camera_entity_id"):
                        if k in body:
                            al[k] = str(body[k] or "").strip()[:120]
                    if isinstance(body.get("webhooks"), dict):
                        for wk in ("serverchan_key", "bark_url", "telegram_bot_token", "telegram_chat_id", "wecom_webhook"):
                            if wk in body["webhooks"] and body["webhooks"][wk] is not None:
                                val = str(body["webhooks"][wk]).strip()[:300]
                                if val != "__KEEP__":
                                    wh[wk] = val
                    al["webhooks"] = wh
                    cfg["alerts"] = al
                    if isinstance(body.get("security"), dict):
                        sec = dict(cfg.get("security") or {})
                        sb = body["security"]
                        if "lan_bypass" in sb:
                            sec["lan_bypass"] = bool(sb["lan_bypass"])
                        if "display_pin" in sb and sb["display_pin"] != "__KEEP__":
                            sec["display_pin"] = str(sb["display_pin"] or "").strip()[:16]
                        if "guest_token" in sb and sb["guest_token"] != "__KEEP__":
                            sec["guest_token"] = str(sb["guest_token"] or "").strip()[:64]
                        cfg["security"] = sec
                    if isinstance(body.get("entrance"), dict):
                        ent = dict(cfg.get("entrance") or {})
                        eb = body["entrance"]
                        if "amap_key" in eb and eb["amap_key"] != "__KEEP__":
                            ent["amap_key"] = str(eb["amap_key"] or "").strip()[:80]
                        for ek in ("origin_lnglat", "dest_lnglat", "origin_label", "dest_label"):
                            if ek in eb and eb[ek] is not None:
                                ent[ek] = str(eb[ek] or "").strip()[:48]
                        if "commute_mode" in eb:
                            cm = str(eb["commute_mode"] or "driving").strip().lower()
                            ent["commute_mode"] = cm if cm in ("driving", "walking", "riding", "transit") else "driving"
                        cfg["entrance"] = ent
                    if isinstance(body.get("presence_policy"), dict):
                        pp = dict(cfg.get("presence_policy") or {})
                        pb = body["presence_policy"]
                        if "enabled" in pb:
                            pp["enabled"] = bool(pb["enabled"])
                        for pk in ("presence_entity_id", "lux_entity_id"):
                            if pk in pb:
                                pp[pk] = str(pb[pk] or "").strip()[:120]
                        if "idle_minutes" in pb:
                            pp["idle_minutes"] = max(1, min(180, int(pb["idle_minutes"] or 15)))
                        cfg["presence_policy"] = pp
                    if isinstance(body.get("backup"), dict):
                        bb = body["backup"]
                        if "rclone_remote" in bb:
                            bk = dict(cfg.get("backup") or {})
                            bk["rclone_remote"] = str(bb["rclone_remote"] or "").strip()[:200]
                            cfg["backup"] = bk
                        if "offsite_target" in bb:
                            obk = dict(cfg.get("offsite_backup") or {})
                            obk["target"] = str(bb["offsite_target"] or "").strip()[:200]
                            cfg["offsite_backup"] = obk
                    save_config(cfg)
                self._send_json({"ok": True})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/alerts/test-webhook":
            try:
                from services import smart_hub as _sh
                res = _sh.dispatch_webhooks("FramePad 测试提醒", "这是一条来自管理台的统一推送测试消息。")
                self._send_json({"ok": True, "results": res})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/broadcast":
            try:
                body = self._read_json()
                text = str(body.get("text") or "").strip()[:300]
                if not text:
                    self._send_json({"ok": False, "error": "消息内容不能为空"}, 400)
                    return
                author = str(body.get("author") or "家人").strip()[:24] or "家人"
                ttl_h = max(1, min(168, int(body.get("ttl_hours") or 24)))
                out = {"ok": True, "note": False, "speak": False, "webhooks": []}
                if body.get("to_note", True):
                    _device_mod.add_family_note(text=text, author=author, target_device="", ttl_hours=ttl_h)
                    out["note"] = True
                if body.get("to_speak", False):
                    al_cfg = (ensure_config().get("alerts") or {})
                    spk = str(al_cfg.get("speaker_entity_id") or "").strip()
                    if spk:
                        from services import display_hub as _dh
                        sr = _dh.haos_speak(spk, text)
                        out["speak"] = bool(sr.get("ok"))
                if body.get("to_webhook", False):
                    from services import smart_hub as _sh
                    out["webhooks"] = _sh.dispatch_webhooks(f"{author} 的家庭消息", text)
                self._send_json(out)
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/fleet/rollout":
            try:
                body = self._read_json()
                targets = body.get("targets") or []
                action = str(body.get("action") or "restart_kiosk")
                if not targets:
                    cpath = os.path.join(CACHE_DIR, "display_clients.json")
                    if os.path.isfile(cpath):
                        dc = json.load(open(cpath, "r", encoding="utf-8")) or {}
                        targets = list(dc.keys())
                queued = []
                for cid in targets:
                    req = urllib.request.Request(
                        "http://127.0.0.1:61210/display/clients/command",
                        data=json.dumps({"client": cid, "cmd": action}).encode("utf-8"),
                        headers={"Content-Type": "application/json"},
                        method="POST",
                    )
                    try:
                        with urllib.request.urlopen(req, timeout=3.0) as r:
                            res = json.loads(r.read().decode("utf-8"))
                            if res.get("ok"):
                                queued.append(cid)
                    except Exception:
                        pass
                self._send_json({"ok": True, "queued": queued, "action": action})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/fleet/update-pc":
            try:
                from services import display_hub as _dh
                res = _dh.send_pc_command("update_now", None)
                self._send_json({"ok": bool(res.get("ok")), **res})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/fleet/capability":
            try:
                body = self._read_json()
                dev_id = str(body.get("id") or "").strip()
                if not dev_id:
                    self._send_json({"ok": False, "error": "missing id"}, 400)
                    return
                all_d = _device_mod.list_all_devices().get("devices") or []
                target = next((x for x in all_d if x.get("id") == dev_id), None)
                if not target:
                    self._send_json({"ok": False, "error": "device not found"}, 404)
                    return
                ovr = dict(target.get("overrides") or {})
                ovr["photoUseTranscodedVideos"] = bool(body.get("photoUseTranscodedVideos", False))
                ovr["photoTranscodeMaxHeight"] = int(body.get("photoTranscodeMaxHeight", 720) or 720)
                _device_mod.save_device_profile({**target, "overrides": ovr})
                self._send_json({"ok": True, "id": dev_id, "photoUseTranscodedVideos": ovr["photoUseTranscodedVideos"], "photoTranscodeMaxHeight": ovr["photoTranscodeMaxHeight"]})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/admin/alerts/dismiss":
            try:
                body = self._read_json()
                from services import smart_hub as _sh
                self._send_json(_sh.dismiss_alert(str(body.get("id") or "all")))
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/admin/auto-rules":
            try:
                body = self._read_json()
                from services import smart_hub as _sh
                self._send_json(_sh.save_auto_rule(body))
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/admin/auto-rules/delete":
            try:
                body = self._read_json()
                from services import smart_hub as _sh
                self._send_json(_sh.delete_auto_rule(str(body.get("id") or "")))
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 400)
            return

        if path == "/api/admin/action":
            try:
                body = self._read_json()
                act = str(body.get("action") or "").strip()
                from services import smart_hub as _sh, video_transcoder as _vt, vision_and_ops_hub as _vo
                if act == "enforce_budgets":
                    self._send_json({"ok": True, "action": act, "result": _vt.enforce_storage_budgets()})
                elif act == "backup_now":
                    self._send_json({"ok": True, "action": act, "result": _sh.run_data_backup(keep=7)})
                elif act == "backup_offsite":
                    res = _vo.run_offsite_backup_sync()
                    self._send_json({**res, "action": act})
                elif act == "push_digest":
                    res = _vo.generate_weekly_digest(push=True)
                    self._send_json({**res, "action": act})
                else:
                    self._send_json({"ok": False, "error": f"unknown action: {act}"}, 400)
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        if path == "/api/service":
            try:
                body = self._read_json()
                unit = body.get("unit", "")
                action = body.get("action", "")
                if unit not in MANAGED_UNITS:
                    self._send_json({"ok": False, "error": "不允许操作的单元"}, 400)
                    return
                if action not in ("start", "stop", "restart", "enable", "disable"):
                    self._send_json({"ok": False, "error": "不支持的操作"}, 400)
                    return
                rc, _, err = run_cmd(["systemctl", action, unit], timeout=20)
                self._send_json({"ok": rc == 0, "unit": unit, "action": action, "error": err, "status": get_unit_status(unit)})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, 500)
            return

        self.send_response(404)
        self.end_headers()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--init-nginx", action="store_true", help="Render nginx config, reload nginx, and exit")
    args = parser.parse_args()

    cfg, _ = validate_and_sanitize_config(ensure_config())
    warnings = render_nginx_files(cfg)
    for w in warnings:
        print(f"[warn] {w}", flush=True)
    if args.init_nginx:
        return

    _start_auto_update_loop()
    class _FastAdminServer(ThreadingHTTPServer):
        request_queue_size = 64
        daemon_threads = True
    server = _FastAdminServer(("127.0.0.1", 61211), AdminHandler)
    print("FramePad Server Admin listening on 127.0.0.1:61211 (backlog=64)", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
