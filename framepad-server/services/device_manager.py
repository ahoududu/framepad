import copy
import json
import os
import re
import threading
import time
import urllib.error
import urllib.request

from config.shared_config import CONFIG_PATH

DEVICES_PATH = os.path.abspath(
    os.environ.get("FRAMEPAD_DEVICES_PATH")
    or os.path.join(os.path.dirname(CONFIG_PATH), "devices.json")
)

_LOCK = threading.Lock()
ONLINE_TIMEOUT_SEC = 120
COMMAND_TTL_SEC = 300

ALLOWED_COMMANDS = {
    "refresh",
    "next_photo",
    "prev_photo",
    "toggle_night_clock",
    "night_clock_on",
    "night_clock_off",
    "toggle_pause",
    "clean_lock",
    "sync_config",
    "start_web_config",
}


def _default_store() -> dict:
    return {
        "sync_token": "",
        "common_config": {},
        "devices": {},
    }


def _normalize_device_id(raw: str) -> str:
    cleaned = re.sub(r"[^a-zA-Z0-9_-]+", "-", (raw or "").strip()).strip("-_").lower()
    return cleaned[:48] or "tablet-default"


def _load_unlocked() -> dict:
    os.makedirs(os.path.dirname(DEVICES_PATH), exist_ok=True)
    if not os.path.exists(DEVICES_PATH):
        data = _default_store()
        _save_unlocked(data)
        return data
    try:
        with open(DEVICES_PATH, "r", encoding="utf-8") as f:
            raw = json.load(f)
    except Exception:
        return _default_store()
    base = _default_store()
    if isinstance(raw, dict):
        base["sync_token"] = str(raw.get("sync_token", "") or "")
        if isinstance(raw.get("common_config"), dict):
            base["common_config"] = raw["common_config"]
        if isinstance(raw.get("devices"), dict):
            base["devices"] = raw["devices"]
    return base


def _save_unlocked(store: dict) -> None:
    os.makedirs(os.path.dirname(DEVICES_PATH), exist_ok=True)
    tmp = f"{DEVICES_PATH}.{os.getpid()}.tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(store, f, ensure_ascii=False, indent=2)
        f.write("\n")
    try:
        os.chmod(tmp, 0o600)
    except OSError:
        pass
    os.replace(tmp, DEVICES_PATH)


def compute_effective_config(common_cfg: dict, device_entry: dict) -> dict:
    use_common = device_entry.get("use_common", True)
    overrides = device_entry.get("overrides") or {}
    if not use_common:
        return copy.deepcopy(overrides)
    merged = copy.deepcopy(common_cfg or {})
    for k, v in overrides.items():
        if v is not None:
            merged[k] = copy.deepcopy(v)
    return merged


def diff_against_common(full_cfg: dict, common_cfg: dict) -> dict:
    """Extracts only keys whose values differ from common_cfg."""
    if not common_cfg:
        return copy.deepcopy(full_cfg or {})
    overrides = {}
    for k, v in (full_cfg or {}).items():
        if k not in common_cfg or common_cfg[k] != v:
            overrides[k] = copy.deepcopy(v)
    return overrides


def _format_device_view(store: dict, dev_id: str, dev: dict, now: float) -> dict:
    hb = dev.get("last_heartbeat") or {}
    last_at = float(hb.get("at", 0) or 0)
    online = bool(last_at > 0 and (now - last_at) <= ONLINE_TIMEOUT_SEC)
    effective = compute_effective_config(store.get("common_config", {}), dev)
    valid_cmds = [
        c for c in (dev.get("pending_commands") or [])
        if (now - float(c.get("created_at", 0) or 0)) <= COMMAND_TTL_SEC
    ]
    return {
        "id": dev_id,
        "name": dev.get("name") or dev_id,
        "room": dev.get("room") or "",
        "use_common": bool(dev.get("use_common", True)),
        "overrides": copy.deepcopy(dev.get("overrides") or {}),
        "effective_config": effective,
        "revision": int(dev.get("revision", 0) or 0),
        "updated_at": float(dev.get("updated_at", 0) or 0),
        "online": online,
        "last_heartbeat": copy.deepcopy(hb),
        "pending_commands": valid_cmds,
    }


def list_all_devices() -> dict:
    now = time.time()
    with _LOCK:
        store = _load_unlocked()
        devices_list = [
            _format_device_view(store, dev_id, dev, now)
            for dev_id, dev in sorted(store["devices"].items())
        ]
        return {
            "sync_token": store.get("sync_token", ""),
            "common_config": copy.deepcopy(store.get("common_config", {})),
            "devices": devices_list,
        }


def list_profile_summaries() -> list[dict]:
    now = time.time()
    with _LOCK:
        store = _load_unlocked()
        out = []
        for dev_id, dev in sorted(store["devices"].items()):
            hb = dev.get("last_heartbeat") or {}
            last_at = float(hb.get("at", 0) or 0)
            out.append({
                "id": dev_id,
                "name": dev.get("name") or dev_id,
                "room": dev.get("room") or "",
                "revision": int(dev.get("revision", 0) or 0),
                "online": bool(last_at > 0 and (now - last_at) <= ONLINE_TIMEOUT_SEC),
            })
        return out


def verify_sync_token(provided: str | None) -> bool:
    with _LOCK:
        store = _load_unlocked()
        expected = str(store.get("sync_token", "") or "").strip()
        if not expected:
            return True
        return (provided or "").strip() == expected


def save_common_config(common_cfg: dict, sync_token: str | None = None, bump_devices: bool = True) -> dict:
    now = time.time()
    with _LOCK:
        store = _load_unlocked()
        if isinstance(common_cfg, dict):
            store["common_config"] = copy.deepcopy(common_cfg)
        if sync_token is not None:
            store["sync_token"] = str(sync_token).strip()
        affected = []
        if bump_devices:
            for dev_id, dev in store["devices"].items():
                if dev.get("use_common", True):
                    dev["revision"] = int(dev.get("revision", 0) or 0) + 1
                    dev["updated_at"] = now
                    affected.append(dev_id)
        _save_unlocked(store)
        views = [_format_device_view(store, did, store["devices"][did], now) for did in affected]
        return {"common_config": store["common_config"], "sync_token": store["sync_token"], "affected": views}


def save_device_profile(payload: dict) -> dict:
    now = time.time()
    dev_id = _normalize_device_id(payload.get("id") or payload.get("device_id") or "")
    with _LOCK:
        store = _load_unlocked()
        existing = store["devices"].get(dev_id) or {
            "id": dev_id,
            "name": dev_id,
            "room": "",
            "use_common": True,
            "overrides": {},
            "revision": 0,
            "updated_at": now,
            "last_heartbeat": {},
            "pending_commands": [],
        }
        if "name" in payload:
            existing["name"] = str(payload["name"] or dev_id).strip()
        if "room" in payload:
            existing["room"] = str(payload["room"] or "").strip()
        if "use_common" in payload:
            existing["use_common"] = bool(payload["use_common"])

        if isinstance(payload.get("overrides"), dict):
            existing["overrides"] = copy.deepcopy(payload["overrides"])
        elif isinstance(payload.get("effective_config"), dict):
            if existing.get("use_common", True):
                existing["overrides"] = diff_against_common(payload["effective_config"], store.get("common_config", {}))
            else:
                existing["overrides"] = copy.deepcopy(payload["effective_config"])

        existing["revision"] = max(1, int(existing.get("revision", 0) or 0) + 1)
        existing["updated_at"] = now
        store["devices"][dev_id] = existing
        _save_unlocked(store)
        return _format_device_view(store, dev_id, existing, now)


def delete_device_profile(device_id: str) -> bool:
    dev_id = _normalize_device_id(device_id)
    with _LOCK:
        store = _load_unlocked()
        if dev_id not in store["devices"]:
            return False
        del store["devices"][dev_id]
        _save_unlocked(store)
        return True


def record_upload_from_tablet(device_id: str, name: str, room: str, cfg: dict) -> dict:
    now = time.time()
    dev_id = _normalize_device_id(device_id)
    with _LOCK:
        store = _load_unlocked()
        if not store.get("common_config") and isinstance(cfg, dict) and cfg:
            store["common_config"] = copy.deepcopy(cfg)
        existing = store["devices"].get(dev_id) or {
            "id": dev_id,
            "name": name or dev_id,
            "room": room or "",
            "use_common": True,
            "overrides": {},
            "revision": 0,
            "updated_at": now,
            "last_heartbeat": {},
            "pending_commands": [],
        }
        if name:
            existing["name"] = name.strip()
        if room:
            existing["room"] = room.strip()
        if existing.get("use_common", True):
            existing["overrides"] = diff_against_common(cfg, store.get("common_config", {}))
        else:
            existing["overrides"] = copy.deepcopy(cfg)
        next_rev = max(1, int(existing.get("revision", 0) or 0) + 1)
        existing["revision"] = next_rev
        existing["updated_at"] = now
        hb = existing.get("last_heartbeat") or {}
        hb["applied_revision"] = next_rev
        existing["last_heartbeat"] = hb
        store["devices"][dev_id] = existing
        _save_unlocked(store)
        return _format_device_view(store, dev_id, existing, now)


def get_device_config_for_tablet(device_id: str) -> dict | None:
    dev_id = _normalize_device_id(device_id)
    with _LOCK:
        store = _load_unlocked()
        dev = store["devices"].get(dev_id)
        if not dev:
            return None
        return {
            "device_id": dev_id,
            "name": dev.get("name") or dev_id,
            "room": dev.get("room") or "",
            "revision": int(dev.get("revision", 0) or 0),
            "config": compute_effective_config(store.get("common_config", {}), dev),
        }


def process_heartbeat(payload: dict, remote_ip: str = "") -> dict:
    now = time.time()
    dev_id = _normalize_device_id(payload.get("device_id") or payload.get("id") or "")
    applied_rev = int(payload.get("applied_revision", 0) or 0)

    with _LOCK:
        store = _load_unlocked()
        dev = store["devices"].get(dev_id)
        if dev is None:
            has_common = bool(store.get("common_config"))
            dev = {
                "id": dev_id,
                "name": str(payload.get("name") or payload.get("model") or dev_id).strip(),
                "room": str(payload.get("room") or "").strip(),
                "use_common": True,
                "overrides": {},
                "revision": 1 if has_common else 0,
                "updated_at": now,
                "last_heartbeat": {},
                "pending_commands": [],
            }
            store["devices"][dev_id] = dev

        ip_val = str(payload.get("ip") or remote_ip or "").strip()
        hb = {
            "at": now,
            "ip": ip_val,
            "http_port": int(payload.get("http_port", 0) or 0),
            "model": str(payload.get("model") or "").strip(),
            "app_version": str(payload.get("app_version") or "").strip(),
            "battery_pct": int(payload.get("battery_pct", -1) if payload.get("battery_pct") is not None else -1),
            "charging": bool(payload.get("charging", False)),
            "applied_revision": applied_rev,
            "current_photo": str(payload.get("current_photo") or "").strip()[:120],
        }
        dev["last_heartbeat"] = hb

        raw_cmds = dev.get("pending_commands") or []
        due_cmds = [
            {"command": c.get("command"), "payload": c.get("payload") or {}, "created_at": c.get("created_at")}
            for c in raw_cmds
            if (now - float(c.get("created_at", 0) or 0)) <= COMMAND_TTL_SEC
        ]
        dev["pending_commands"] = []

        server_rev = int(dev.get("revision", 0) or 0)
        config_update = None
        if server_rev > applied_rev:
            eff = compute_effective_config(store.get("common_config", {}), dev)
            if eff:
                config_update = eff

        _save_unlocked(store)
        return {
            "ok": True,
            "device_id": dev_id,
            "server_revision": server_rev,
            "config_update": config_update,
            "commands": due_cmds,
        }


def queue_or_push_command(device_id: str, command: str, cmd_payload: dict | None = None) -> dict:
    cmd = (command or "").strip()
    if cmd not in ALLOWED_COMMANDS:
        raise ValueError(f"不支持的远程指令: {cmd}")
    now = time.time()
    dev_id = _normalize_device_id(device_id)
    payload_dict = cmd_payload if isinstance(cmd_payload, dict) else {}

    with _LOCK:
        store = _load_unlocked()
        dev = store["devices"].get(dev_id)
        if not dev:
            raise KeyError(f"未找到设备: {dev_id}")
        hb = dev.get("last_heartbeat") or {}
        ip = str(hb.get("ip") or "").strip()
        port = int(hb.get("http_port", 0) or 0)

    # Try direct instant push if tablet ConfigWebServer port is active
    if ip and port > 0:
        pushed = _http_post_json(f"http://{ip}:{port}/api/command", {"command": cmd, "payload": payload_dict}, timeout=2.0)
        if pushed.get("ok"):
            return {"ok": True, "mode": "direct_push", "target": f"{ip}:{port}"}

    # Fallback: enqueue into pending_commands for next heartbeat (<=30s)
    with _LOCK:
        store = _load_unlocked()
        dev = store["devices"].get(dev_id)
        if not dev:
            raise KeyError(f"未找到设备: {dev_id}")
        cmds = [
            c for c in (dev.get("pending_commands") or [])
            if (now - float(c.get("created_at", 0) or 0)) <= COMMAND_TTL_SEC
        ]
        cmds.append({"command": cmd, "payload": payload_dict, "created_at": now})
        dev["pending_commands"] = cmds[-12:]
        _save_unlocked(store)
    return {"ok": True, "mode": "queued_for_heartbeat"}


def push_effective_config_to_device(device_view: dict) -> dict:
    hb = device_view.get("last_heartbeat") or {}
    ip = str(hb.get("ip") or "").strip()
    port = int(hb.get("http_port", 0) or 0)
    eff = device_view.get("effective_config") or {}
    if not eff:
        return {"pushed": False, "reason": "empty_config"}
    if ip and port > 0:
        body = copy.deepcopy(eff)
        body["configRevision"] = int(device_view.get("revision", 0) or 0)
        res = _http_post_json(f"http://{ip}:{port}/api/config", body, timeout=2.5)
        if res.get("ok"):
            return {"pushed": True, "mode": "direct_http", "target": f"{ip}:{port}"}
        return {"pushed": False, "mode": "queued_heartbeat", "reason": res.get("error", "unreachable")}
    return {"pushed": False, "mode": "queued_heartbeat", "reason": "no_active_web_port"}


def _http_post_json(url: str, payload: dict, timeout: float = 2.5) -> dict:
    try:
        raw = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        req = urllib.request.Request(
            url,
            data=raw,
            headers={"Content-Type": "application/json; charset=utf-8"},
            method="POST",
        )
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            txt = resp.read().decode("utf-8", errors="replace")
            try:
                return json.loads(txt)
            except Exception:
                return {"ok": 200 <= resp.status < 300}
    except Exception as exc:
        return {"ok": False, "error": str(exc)}
