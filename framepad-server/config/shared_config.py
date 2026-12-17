import copy
import json
import os
import threading

BASE_DIR = os.path.abspath(
    os.environ.get("FRAMEPAD_HOME")
    or os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
)
CONFIG_PATH = os.path.abspath(
    os.environ.get("FRAMEPAD_CONFIG_PATH")
    or os.path.join(BASE_DIR, "config", "config.json")
)
CACHE_DIR = os.path.abspath(
    os.environ.get("FRAMEPAD_CACHE_DIR")
    or os.path.join(BASE_DIR, "cache", "photos")
)
STATIC_DIR = os.path.join(BASE_DIR, "static")
SERVICES_DIR = os.path.join(BASE_DIR, "services")
LOGS_DIR = os.path.join(BASE_DIR, "logs")

_LOCK = threading.Lock()

DEFAULT_CONFIG = {
    "admin": {
        "auth_enabled": False,
        "username": "admin",
        "password": "",
    },
    "snmp": {
        "listen_port": 61208,
        "poll_interval_sec": 5,
        "timeout_sec": 2,
        "retries": 1,
        "cpu_aggregate": "avg",
        "mem_aggregate": "avg",
        "nodes": [],
    },
    "photo": {
        "listen_port": 61209,
        "web_prefix": "/framepad-photos",
        "roots": ["/media/photo"],
        "video_roots": ["/media/video"],
        "video_enabled": True,
        "video_ratio_pct": 15,
        "video_exts": [".mp4", ".mov", ".m4v", ".webm"],
        "skip_dirs": ["@eaDir", ".qsync", ".syncing_db", "#recycle", "无法转码视频"],
        "allowed_exts": [".jpg", ".jpeg", ".png", ".webp", ".bmp", ".heic"],
        "default_limit": 500,
        "default_sort": "shuffle",
        "scan_interval_hours": 2,
        "cache_max_age_sec": 604800,
        "thumb_enabled": True,
        "thumb_max_width": 2048,
        "thumb_quality": 84,
        "thumb_cache_max_mb": 512,
        "preload_count": 12,
    },
    "local_glances": {
        "enabled": False,
        "port": 61212,
        "disable_webui": True,
        "allow_fs": "nfs,nfs4,cifs",
    },
}


def deep_merge(base: dict, override: dict) -> dict:
    out = copy.deepcopy(base)
    for k, v in (override or {}).items():
        if isinstance(v, dict) and isinstance(out.get(k), dict):
            out[k] = deep_merge(out[k], v)
        else:
            out[k] = copy.deepcopy(v)
    return out


def ensure_config() -> dict:
    with _LOCK:
        os.makedirs(os.path.dirname(CONFIG_PATH), exist_ok=True)
        if not os.path.exists(CONFIG_PATH):
            save_config_unlocked(DEFAULT_CONFIG)
            return copy.deepcopy(DEFAULT_CONFIG)
        with open(CONFIG_PATH, "r", encoding="utf-8") as f:
            raw = json.load(f)
        return deep_merge(DEFAULT_CONFIG, raw)


def save_config_unlocked(cfg: dict) -> None:
    tmp = f"{CONFIG_PATH}.{os.getpid()}.tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(cfg, f, ensure_ascii=False, indent=2)
        f.write("\n")
    try:
        os.chmod(tmp, 0o600)
    except OSError:
        pass
    os.replace(tmp, CONFIG_PATH)


def save_config(cfg: dict) -> dict:
    merged = deep_merge(DEFAULT_CONFIG, cfg)
    with _LOCK:
        save_config_unlocked(merged)
    return merged


def get_config_mtime() -> float:
    try:
        return os.stat(CONFIG_PATH).st_mtime
    except FileNotFoundError:
        return 0.0
