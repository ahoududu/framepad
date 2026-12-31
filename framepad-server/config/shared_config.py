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
        "video_cache_max_mb": 1536,
        "recap_cache_max_mb": 512,
        "preload_count": 12,
        "filter_non_scenic": True,
        "non_scenic_keywords": ["screenshot", "screen_shot", "截屏", "截图", "wx_camera", "invoice", "发票", "身份证", "房产证", "qrcode", "二维码"],
        "collapse_bursts": True,
        "on_this_day_window_days": 3,
        "upload_subdir": "家庭快传",
        "bgm_roots": ["/media/music"],
    },
    "local_glances": {
        "enabled": False,
        "port": 61212,
        "disable_webui": True,
        "allow_fs": "nfs,nfs4,cifs",
    },
    "updater": {
        "auto_check": True,
        "auto_apply": False,
        "check_interval_hours": 12,
        "proxy_url": "",
        "mirror_prefixes": [],
    },
    "alerts": {
        "enabled": True,
        "cooldown_min": 20,
        "cpu_temp_warn_c": 75,
        "disk_temp_warn_c": 55,
        "disk_usage_warn_pct": 88,
        "high_power_warn_w": 3200,
        "ac_on_hours_warn": 3.0,
        "speak_enabled": False,
        "speaker_entity_id": "",
        "doorbell_entity_id": "",
        "doorbell_camera_entity_id": "",
        "webhooks": {
            "serverchan_key": "",
            "bark_url": "",
            "telegram_bot_token": "",
            "telegram_chat_id": "",
            "wecom_webhook": "",
        },
    },
    "security": {
        "display_pin": "",
        "guest_token": "",
        "lan_bypass": True,
    },
    "entrance": {
        "amap_key": "",
        "origin_lnglat": "",
        "dest_lnglat": "",
        "origin_label": "家",
        "dest_label": "公司",
        "commute_mode": "driving",
    },
    "ai": {
        "opencv_enabled": True,
        "use_hw_accel": False,
        "vaapi_transcode": True,
        "sface_threshold": 0.363,
    },
    "presence_policy": {
        "enabled": False,
        "presence_entity_id": "",
        "lux_entity_id": "",
        "idle_minutes": 15,
    },
    "backup": {
        "rclone_remote": "",
    },
    "offsite_backup": {
        "target": "",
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
        try:
            with open(CONFIG_PATH, "r", encoding="utf-8") as f:
                raw = json.load(f)
            if not isinstance(raw, dict):
                raise ValueError("config root must be JSON object")
            return deep_merge(DEFAULT_CONFIG, raw)
        except Exception as exc:
            # Fail-safe: do not silently drop admin auth when config.json is unreadable/corrupted
            raise RuntimeError(f"配置文件解析失败 ({CONFIG_PATH}): {exc}") from exc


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


def validate_and_sanitize_config(cfg: dict) -> tuple[dict, list[str]]:
    merged = deep_merge(DEFAULT_CONFIG, cfg if isinstance(cfg, dict) else {})
    warnings: list[str] = []

    def _clamp_int(d: dict, key: str, lo: int, hi: int, default: int) -> None:
        try:
            v = int(d.get(key, default))
        except (TypeError, ValueError):
            v = default
            warnings.append(f"{key} 非整数，已恢复默认 {default}")
        clamped = max(lo, min(hi, v))
        if clamped != v:
            warnings.append(f"{key} 超出范围 ({lo}~{hi})，已修正为 {clamped}")
        d[key] = clamped

    snmp = merged["snmp"]
    _clamp_int(snmp, "listen_port", 1024, 65535, 61208)
    _clamp_int(snmp, "poll_interval_sec", 1, 60, 5)
    _clamp_int(snmp, "timeout_sec", 1, 10, 2)
    _clamp_int(snmp, "retries", 0, 5, 1)
    if snmp.get("cpu_aggregate") not in ("avg", "max"):
        snmp["cpu_aggregate"] = "avg"
    if snmp.get("mem_aggregate") not in ("avg", "max"):
        snmp["mem_aggregate"] = "avg"
    clean_nodes = []
    seen_ids = set()
    for i, node in enumerate(snmp.get("nodes") or []):
        if not isinstance(node, dict):
            continue
        n = copy.deepcopy(node)
        nid = str(n.get("id") or f"nas-{i+1}").strip()
        if nid in seen_ids:
            nid = f"{nid}-{i+1}"
        seen_ids.add(nid)
        n["id"] = nid
        n["host"] = str(n.get("host") or "").strip()
        _clamp_int(n, "port", 1, 65535, 161)
        if n.get("version") not in ("v1", "v2c", "v3"):
            n["version"] = "v3"
        if n.get("template") not in ("linux_omv", "qnap_qts", "generic_snmp"):
            n["template"] = "generic_snmp"
        if not n["host"] and n.get("enabled"):
            warnings.append(f"SNMP 节点 {nid} 主机地址为空，建议填写或禁用")
        clean_nodes.append(n)
    snmp["nodes"] = clean_nodes

    photo = merged["photo"]
    _clamp_int(photo, "listen_port", 1024, 65535, 61209)
    _clamp_int(photo, "default_limit", 1, 500, 500)
    _clamp_int(photo, "scan_interval_hours", 1, 168, 2)
    _clamp_int(photo, "cache_max_age_sec", 0, 31536000, 604800)
    _clamp_int(photo, "thumb_max_width", 480, 3840, 2048)
    _clamp_int(photo, "thumb_quality", 50, 95, 84)
    _clamp_int(photo, "thumb_cache_max_mb", 64, 8192, 512)
    _clamp_int(photo, "video_cache_max_mb", 128, 16384, 1536)
    _clamp_int(photo, "recap_cache_max_mb", 64, 8192, 512)
    _clamp_int(photo, "preload_count", 0, 30, 12)
    _clamp_int(photo, "video_ratio_pct", 0, 100, 15)
    _clamp_int(photo, "on_this_day_window_days", 0, 15, 3)
    if photo.get("default_sort") not in ("shuffle", "sequential"):
        photo["default_sort"] = "shuffle"
    photo["filter_non_scenic"] = bool(photo.get("filter_non_scenic", True))
    photo["collapse_bursts"] = bool(photo.get("collapse_bursts", True))
    photo["non_scenic_keywords"] = [
        str(k).strip().lower()
        for k in (photo.get("non_scenic_keywords") or [])
        if str(k).strip()
    ]
    photo["skip_dirs"] = [
        str(s).strip() for s in (photo.get("skip_dirs") or []) if str(s).strip()
    ]
    photo["allowed_exts"] = [
        (("." + str(e).strip().lstrip(".")) if not str(e).strip().startswith(".") else str(e).strip()).lower()
        for e in (photo.get("allowed_exts") or [".jpg", ".jpeg", ".png", ".webp", ".bmp", ".heic"])
        if str(e).strip()
    ] or [".jpg", ".jpeg", ".png", ".webp", ".bmp", ".heic"]
    photo["video_exts"] = [
        (("." + str(e).strip().lstrip(".")) if not str(e).strip().startswith(".") else str(e).strip()).lower()
        for e in (photo.get("video_exts") or [".mp4", ".mov", ".m4v", ".webm"])
        if str(e).strip()
    ] or [".mp4", ".mov", ".m4v", ".webm"]
    raw_subdir = str(photo.get("upload_subdir") or "家庭快传").replace("/", "").replace("\\", "").strip()
    raw_subdir = raw_subdir.lstrip(".")
    photo["upload_subdir"] = "家庭快传" if raw_subdir in ("", ".", "..") or ".." in raw_subdir else raw_subdir
    if snmp["listen_port"] in (61210, 61211):
        warnings.append(f"snmp.listen_port ({snmp['listen_port']}) 与内部服务端口冲突，已回退 61208")
        snmp["listen_port"] = 61208
    if photo["listen_port"] in (snmp["listen_port"], 61210, 61211):
        fallback_photo = 61209 if 61209 != snmp["listen_port"] else 61213
        warnings.append(f"photo.listen_port ({photo['listen_port']}) 与其他服务端口冲突，已调整为 {fallback_photo}")
        photo["listen_port"] = fallback_photo

    def _safe_nginx_token(s: str) -> str:
        t = str(s or "").replace("\r", "").replace("\n", "").replace(";", "").replace("{", "").replace("}", "")
        t = t.replace("#", "").replace('"', "").replace("'", "").strip()
        return t

    wp = _safe_nginx_token(photo.get("web_prefix", "/framepad-photos")) or "/framepad-photos"
    if not wp.startswith("/"):
        wp = "/" + wp
    photo["web_prefix"] = wp
    photo["roots"] = [p for p in (_safe_nginx_token(r) for r in (photo.get("roots") or [])) if p] or ["/media/photo"]
    photo["video_roots"] = [p for p in (_safe_nginx_token(r) for r in (photo.get("video_roots") or [])) if p]
    photo["bgm_roots"] = [p for p in (_safe_nginx_token(r) for r in (photo.get("bgm_roots") or [])) if p]

    lg = merged["local_glances"]
    _clamp_int(lg, "port", 1024, 65535, 61212)

    adm = merged["admin"]
    adm["username"] = str(adm.get("username") or "admin").strip() or "admin"
    if adm.get("auth_enabled") and not str(adm.get("password") or "").strip():
        warnings.append("已勾选后台认证但密码为空，认证暂未实际生效")

    upd = merged["updater"]
    upd["auto_check"] = bool(upd.get("auto_check", True))
    upd["auto_apply"] = bool(upd.get("auto_apply", False))
    _clamp_int(upd, "check_interval_hours", 1, 168, 12)

    al = merged["alerts"]
    _clamp_int(al, "cooldown_min", 1, 240, 20)
    _clamp_int(al, "cpu_temp_warn_c", 45, 105, 75)
    _clamp_int(al, "disk_temp_warn_c", 35, 90, 55)
    _clamp_int(al, "disk_usage_warn_pct", 50, 99, 88)
    _clamp_int(al, "high_power_warn_w", 500, 20000, 3200)

    pp = merged["presence_policy"]
    pp["enabled"] = bool(pp.get("enabled", False))
    _clamp_int(pp, "idle_minutes", 1, 180, 15)

    return merged, warnings


def save_config(cfg: dict) -> dict:
    merged, _ = validate_and_sanitize_config(cfg)
    with _LOCK:
        save_config_unlocked(merged)
    return merged


def get_config_mtime() -> float:
    try:
        return os.stat(CONFIG_PATH).st_mtime
    except FileNotFoundError:
        return 0.0
