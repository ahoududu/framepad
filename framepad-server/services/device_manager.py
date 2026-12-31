import concurrent.futures
import copy
import datetime
import hashlib
import hmac
import ipaddress
import json
import math
import os
import re
import threading
import time
import urllib.error
import urllib.request
import uuid

from config.shared_config import CONFIG_PATH

DEVICES_PATH = os.path.abspath(
    os.environ.get("FRAMEPAD_DEVICES_PATH")
    or os.path.join(os.path.dirname(CONFIG_PATH), "devices.json")
)
SNAPSHOT_DIR = os.path.join(os.path.dirname(DEVICES_PATH), "snapshots")
MAX_SNAPSHOTS = 20

_LOCK = threading.Lock()
ONLINE_TIMEOUT_SEC = 120
COMMAND_TTL_SEC = 300

INT_RANGES = {
    "pcPort": (1, 65535),
    "photoIntervalSec": (5, 300),
    "photoVideoMaxSec": (0, 300),
    "photoTranscodeMaxHeight": (480, 1080),
    "photoOnThisDayWindowDays": (0, 15),
    "photoBgmVolumePct": (0, 100),
    "dayStartHour": (5, 11),
    "dayBrightnessPct": (10, 100),
    "eveningStartHour": (16, 22),
    "eveningBrightnessPct": (5, 80),
    "nightStartHour": (21, 23),
    "nightBrightnessPct": (3, 50),
    "autoNightUnoccupiedMinutes": (0, 240),
    "batteryMinPct": (10, 50),
    "batteryMaxPct": (20, 98),
    "pollIntervalSec": (2, 60),
    "cpuAlertThresholdPct": (50, 99),
    "tempAlertThresholdC": (45, 105),
    "diskAlertThresholdPct": (50, 98),
    "stackedPinnedCount": (0, 5),
    "stackedRotatePageSize": (1, 5),
    "widgetRotateIntervalSec": (3, 60),
    "configRevision": (0, 9999999),
}
FLOAT_RANGES = {
    "frameSplitRatio": (0.38, 0.78),
    "floatingBgAlpha": (0.15, 0.80),
    "floatingCardScale": (0.80, 1.30),
    "uiScale": (0.55, 1.35),
}
ENUM_SETS = {
    "photoProtocol": {"WEBDAV", "IMMICH", "HTTP_INDEX", "LOCAL_DEVICE"},
    "photoSortOrder": {"SHUFFLE", "SEQUENTIAL"},
    "photoScaleMode": {"FIT", "CROP"},
    "photoTransitionStyle": {"CROSSFADE", "KEN_BURNS_PAN", "SLIDE_CLEAN", "INSTANT"},
    "photoFrameStyle": {"AMBIENT_BLUR", "CLEAN_MATTE", "POLAROID_CARD", "CINEMA_LETTERBOX"},
    "layoutMode": {"STACKED", "FLOATING"},
    "stackedFramePosition": {"LEFT", "RIGHT"},
    "calendarDefaultView": {"WEEK", "COLLAPSED", "MONTH"},
}
BOOL_KEYS = {
    "pcAutoDiscover", "pveTrustSelfSigned", "photoIncludeVideos", "photoVideoMuted",
    "photoUseTranscodedVideos", "preferServerHubCache",
    "photoAutoCollage", "photoPlayMotion", "photoAmbientPalette", "photoFilterNonScenic",
    "photoCollapseBursts", "photoGuestSafeMode", "photoPauseWhenUnoccupied",
    "photoWelcomeOnThisDay", "photoBgmEnabled", "photoSyncServerState", "haosProactiveAlerts",
    "autoBrightnessSchedule", "autoNightClockMode", "batteryProtectionEnabled", "keepScreenOn",
    "showCalendarCard", "showPcCard", "showPveCard", "showOmvCard", "showSparklines",
    "stackedAutoRotateEnabled", "floatingAutoRotate", "floatingShowPhotoMeta",
    "guestLockEnabled", "serverSyncEnabled",
}
STR_KEYS = {
    "pcHost", "pcMacAddress", "pveBaseUrl", "pveNode", "pveToken", "omvBaseUrl", "omvWorkbenchUrl",
    "photoSourceUrl", "photoUsername", "photoPassword", "photoHiddenUrlsJson", "photoFavoritesJson",
    "photoFilterText", "photoBgmUrl", "icsUrl", "customEventsJson", "applianceRulesJson", "haosBaseUrl", "haosToken", "haosEntityIds",
    "haosTempEntityId", "haosHumidityEntityId", "haosOutdoorTempEntityId", "haosWeatherEntityId",
    "haosOccupancyEntityId", "haosDoorbellEntityId", "haosChargerSwitchId", "haosFloorplanYaml", "powerTopologyJson", "haosLearnedSchemaJson", "stackedWidgetOrderCsv",
    "floatingTopLeftCsv", "floatingTopRightCsv", "floatingBottomLeftCsv", "floatingBottomRightCsv",
    "serverSyncUrl", "serverDeviceId", "serverSyncToken",
}


def validate_tablet_config_patch(patch: dict) -> tuple[dict, list[str]]:
    """Validates and normalizes FramePadConfig fields while flagging unknown keys or range clamps."""
    if not isinstance(patch, dict):
        return {}, ["配置内容必须是 JSON 对象"]
    clean = {}
    warnings = []
    for k, v in patch.items():
        if k is None:
            continue
        if v is None:
            continue
        if k in INT_RANGES:
            lo, hi = INT_RANGES[k]
            if isinstance(v, bool):
                warnings.append(f"忽略无效布尔值于整数字段 {k}={v!r}")
                continue
            try:
                fval = float(v)
                if not math.isfinite(fval):
                    raise ValueError("non-finite")
                num = int(round(fval)) if isinstance(v, str) and "." in v else int(v)
            except (TypeError, ValueError):
                warnings.append(f"忽略无效整数字段 {k}={v!r}")
                continue
            clamped = max(lo, min(hi, num))
            if clamped != num:
                warnings.append(f"字段 {k} 超出范围 ({lo}~{hi})，已修正为 {clamped}")
            clean[k] = clamped
        elif k in FLOAT_RANGES:
            lo, hi = FLOAT_RANGES[k]
            if isinstance(v, bool):
                warnings.append(f"忽略无效浮点字段 {k}={v!r}")
                continue
            try:
                num = float(v)
                if not math.isfinite(num):
                    raise ValueError("non-finite")
            except (TypeError, ValueError):
                warnings.append(f"忽略无效浮点字段 {k}={v!r}")
                continue
            clamped = round(max(lo, min(hi, num)), 3)
            if abs(clamped - num) > 1e-4:
                warnings.append(f"字段 {k} 超出范围 ({lo}~{hi})，已修正为 {clamped}")
            clean[k] = clamped
        elif k in ENUM_SETS:
            sv = str(v).strip()
            if sv in ENUM_SETS[k]:
                clean[k] = sv
            else:
                warnings.append(f"忽略无效枚举值 {k}={sv!r}")
        elif k in BOOL_KEYS:
            if isinstance(v, bool):
                clean[k] = v
            elif str(v).strip().lower() in ("true", "1", "on", "yes"):
                clean[k] = True
            elif str(v).strip().lower() in ("false", "0", "off", "no"):
                clean[k] = False
            else:
                warnings.append(f"忽略无效布尔字段 {k}={v!r}")
        elif k in STR_KEYS:
            clean[k] = str(v)
        else:
            warnings.append(f"忽略未识别字段 {k}")
    if "batteryMinPct" in clean and "batteryMaxPct" in clean:
        min_b = clean["batteryMinPct"]
        if clean["batteryMaxPct"] < min_b + 10:
            clean["batteryMaxPct"] = min(98, min_b + 10)
            warnings.append(f"batteryMaxPct 已联动修正为 >= {min_b + 10}")
    if "eveningStartHour" in clean and "nightStartHour" in clean:
        ev = clean["eveningStartHour"]
        min_night = min(23, ev + 1)
        if clean["nightStartHour"] < min_night:
            clean["nightStartHour"] = min_night
            warnings.append(f"nightStartHour 已联动修正为 >= {min_night}")
    return clean, warnings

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
        "family_notes": [],
    }


def _normalize_device_id(raw: str) -> str:
    raw_str = (raw or "").strip()
    cleaned = re.sub(r"[^a-zA-Z0-9_-]+", "-", raw_str).strip("-_").lower()
    if cleaned:
        return cleaned[:48]
    if raw_str:
        digest = hashlib.sha1(raw_str.encode("utf-8")).hexdigest()[:8]
        return f"tablet-{digest}"
    return "tablet-default"


def _safe_int(val, default: int = 0) -> int:
    try:
        return int(val)
    except (TypeError, ValueError):
        return default


def _parse_bool(val, default: bool = True) -> bool:
    if isinstance(val, bool):
        return val
    if isinstance(val, (int, float)):
        return bool(val)
    if isinstance(val, str):
        v = val.strip().lower()
        if v in ("true", "1", "yes", "on"):
            return True
        if v in ("false", "0", "no", "off", ""):
            return False
    return default


def _load_unlocked() -> dict:
    os.makedirs(os.path.dirname(DEVICES_PATH), exist_ok=True)
    if not os.path.exists(DEVICES_PATH):
        data = _default_store()
        _save_unlocked(data)
        return data
    try:
        with open(DEVICES_PATH, "r", encoding="utf-8") as f:
            raw = json.load(f)
    except Exception as exc:
        # Preserve corrupted file and recover from latest valid snapshot before refusing overwrite
        corrupt_bak = f"{DEVICES_PATH}.corrupt-{datetime.datetime.now().strftime('%Y%m%d-%H%M%S')}"
        try:
            with open(DEVICES_PATH, "rb") as rf, open(corrupt_bak, "wb") as wf:
                wf.write(rf.read())
        except OSError:
            pass
        if os.path.isdir(SNAPSHOT_DIR):
            snaps = sorted(
                (fn for fn in os.listdir(SNAPSHOT_DIR) if fn.startswith("devices-") and fn.endswith(".json")),
                reverse=True,
            )
            for sfn in snaps:
                try:
                    with open(os.path.join(SNAPSHOT_DIR, sfn), "r", encoding="utf-8") as sf:
                        raw_snap = json.load(sf)
                    if isinstance(raw_snap, dict) and isinstance(raw_snap.get("devices"), dict):
                        _save_unlocked(raw_snap)
                        raw = raw_snap
                        break
                except Exception:
                    continue
            else:
                raise RuntimeError(f"devices.json 损坏且无可用快照恢复: {exc}") from exc
        else:
            raise RuntimeError(f"devices.json 解析失败: {exc}") from exc
    base = _default_store()
    if isinstance(raw, dict):
        base["sync_token"] = str(raw.get("sync_token", "") or "")
        if isinstance(raw.get("common_config"), dict):
            base["common_config"] = raw["common_config"]
        if isinstance(raw.get("devices"), dict):
            base["devices"] = raw["devices"]
        if isinstance(raw.get("family_notes"), list):
            base["family_notes"] = raw["family_notes"]
    return base


def _save_unlocked(store: dict, snapshot_reason: str | None = None) -> None:
    os.makedirs(os.path.dirname(DEVICES_PATH), exist_ok=True)
    if snapshot_reason and os.path.exists(DEVICES_PATH):
        try:
            os.makedirs(SNAPSHOT_DIR, exist_ok=True)
            ts = datetime.datetime.now().strftime("%Y%m%d-%H%M%S-%f")[:19]
            safe_reason = re.sub(r"[^a-zA-Z0-9_-]+", "-", snapshot_reason)[:24] or "auto"
            snap_path = os.path.join(SNAPSHOT_DIR, f"devices-{ts}-{safe_reason}.json")
            with open(DEVICES_PATH, "rb") as rf, open(snap_path, "wb") as wf:
                wf.write(rf.read())
            try:
                os.chmod(snap_path, 0o600)
            except OSError:
                pass
            snaps = sorted(
                fn for fn in os.listdir(SNAPSHOT_DIR)
                if fn.startswith("devices-") and fn.endswith(".json")
            )
            for old in snaps[:-MAX_SNAPSHOTS]:
                try:
                    os.remove(os.path.join(SNAPSHOT_DIR, old))
                except OSError:
                    pass
        except Exception:
            pass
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


def _active_notes_for(store: dict, device_id: str | None = None, now: float | None = None) -> list[dict]:
    ts = now if now is not None else time.time()
    out = []
    for n in store.get("family_notes") or []:
        if not isinstance(n, dict):
            continue
        exp = float(n.get("expires_at", 0) or 0)
        if exp > 0 and exp <= ts:
            continue
        target = str(n.get("target_device") or "").strip().lower()
        if device_id and target and target != device_id.lower():
            continue
        out.append(copy.deepcopy(n))
    return out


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
            "family_notes": _active_notes_for(store, now=now),
        }


def add_family_note(text: str, author: str = "家人", target_device: str = "", ttl_hours: int = 24) -> dict:
    clean_text = (text or "").strip()[:160]
    if not clean_text:
        raise ValueError("留言内容不能为空")
    now = time.time()
    ttl = max(0, int(ttl_hours or 0))
    note = {
        "id": uuid.uuid4().hex[:10],
        "text": clean_text,
        "author": (author or "家人").strip()[:24] or "家人",
        "target_device": _normalize_device_id(target_device) if (target_device or "").strip() else "",
        "created_at": now,
        "expires_at": (now + ttl * 3600) if ttl > 0 else 0,
    }
    with _LOCK:
        store = _load_unlocked()
        active = _active_notes_for(store, now=now)
        active.insert(0, note)
        store["family_notes"] = active[:20]
        _save_unlocked(store)
    return note


def delete_family_note(note_id: str) -> bool:
    nid = (note_id or "").strip()
    if not nid:
        return False
    with _LOCK:
        store = _load_unlocked()
        before = len(store.get("family_notes") or [])
        store["family_notes"] = [n for n in (store.get("family_notes") or []) if n.get("id") != nid]
        if len(store["family_notes"]) == before:
            return False
        _save_unlocked(store)
        return True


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


def has_sync_token() -> bool:
    with _LOCK:
        store = _load_unlocked()
        return bool(str(store.get("sync_token", "") or "").strip())


def verify_sync_token(provided: str | None) -> bool:
    with _LOCK:
        store = _load_unlocked()
        expected = str(store.get("sync_token", "") or "").strip()
        if not expected:
            return True
        return hmac.compare_digest((provided or "").strip().encode("utf-8"), expected.encode("utf-8"))


def save_common_config(common_cfg: dict | None, sync_token: str | None = None, bump_devices: bool = True) -> dict:
    now = time.time()
    clean_common: dict | None = None
    warnings: list[str] = []
    if common_cfg is not None:
        if not isinstance(common_cfg, dict):
            raise ValueError("common_config 必须是 JSON 对象")
        clean_common, warnings = validate_tablet_config_patch(common_cfg)
    with _LOCK:
        store = _load_unlocked()
        if clean_common is not None:
            store["common_config"] = clean_common
        if sync_token is not None:
            store["sync_token"] = str(sync_token).strip()
        affected = []
        if bump_devices:
            for dev_id, dev in store["devices"].items():
                if dev.get("use_common", True):
                    dev["revision"] = int(dev.get("revision", 0) or 0) + 1
                    dev["updated_at"] = now
                    affected.append(dev_id)
        _save_unlocked(store, snapshot_reason="common")
        views = [_format_device_view(store, did, store["devices"][did], now) for did in affected]
        return {"common_config": store["common_config"], "sync_token": store["sync_token"], "affected": views, "warnings": warnings}


def save_device_profile(payload: dict) -> tuple[dict, list[str]]:
    now = time.time()
    dev_id = _normalize_device_id(payload.get("id") or payload.get("device_id") or "")
    warnings: list[str] = []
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
            existing["use_common"] = _parse_bool(payload["use_common"], True)

        if isinstance(payload.get("overrides"), dict):
            clean_ovr, warnings = validate_tablet_config_patch(payload["overrides"])
            existing["overrides"] = clean_ovr
        elif isinstance(payload.get("effective_config"), dict):
            clean_eff, warnings = validate_tablet_config_patch(payload["effective_config"])
            if existing.get("use_common", True):
                existing["overrides"] = diff_against_common(clean_eff, store.get("common_config", {}))
            else:
                existing["overrides"] = clean_eff

        existing["revision"] = max(1, int(existing.get("revision", 0) or 0) + 1)
        existing["updated_at"] = now
        store["devices"][dev_id] = existing
        _save_unlocked(store, snapshot_reason=f"dev-{dev_id}")
        return _format_device_view(store, dev_id, existing, now), warnings


def clone_device_profile(src_id: str, dst_id: str, new_name: str = "", new_room: str = "") -> dict:
    now = time.time()
    s_id = _normalize_device_id(src_id)
    d_id = _normalize_device_id(dst_id)
    if s_id == d_id:
        raise ValueError("目标设备 ID 不能与源设备相同")
    with _LOCK:
        store = _load_unlocked()
        src = store["devices"].get(s_id)
        if not src:
            raise KeyError(f"未找到源设备: {s_id}")
        cloned = {
            "id": d_id,
            "name": (new_name or f"{src.get('name') or s_id} (副本)").strip(),
            "room": (new_room if new_room else src.get("room") or "").strip(),
            "use_common": bool(src.get("use_common", True)),
            "overrides": copy.deepcopy(src.get("overrides") or {}),
            "revision": 1,
            "updated_at": now,
            "last_heartbeat": {},
            "pending_commands": [],
        }
        store["devices"][d_id] = cloned
        _save_unlocked(store, snapshot_reason=f"clone-{d_id}")
        return _format_device_view(store, d_id, cloned, now)


def list_snapshots() -> list[dict]:
    if not os.path.isdir(SNAPSHOT_DIR):
        return []
    out = []
    for fn in sorted(os.listdir(SNAPSHOT_DIR), reverse=True):
        if not (fn.startswith("devices-") and fn.endswith(".json")):
            continue
        p = os.path.join(SNAPSHOT_DIR, fn)
        try:
            st = os.stat(p)
            out.append({"name": fn, "size": st.st_size, "mtime": st.st_mtime})
        except OSError:
            pass
    return out


def restore_snapshot(filename: str) -> dict:
    clean_name = os.path.basename((filename or "").strip())
    if not (clean_name.startswith("devices-") and clean_name.endswith(".json")):
        raise ValueError("无效的快照文件名")
    path = os.path.realpath(os.path.join(SNAPSHOT_DIR, clean_name))
    snap_dir_real = os.path.realpath(SNAPSHOT_DIR)
    if not path.startswith(snap_dir_real + os.sep) or not os.path.isfile(path):
        raise FileNotFoundError("快照文件不存在")
    with _LOCK:
        cur_store = _load_unlocked()
        cur_max_rev = max([_safe_int(d.get("revision", 0), 0) for d in cur_store.get("devices", {}).values()], default=0)
        with open(path, "r", encoding="utf-8") as f:
            raw = json.load(f)
        if not isinstance(raw, dict) or not isinstance(raw.get("devices"), dict):
            raise ValueError("快照文件格式无效")
        now = time.time()
        clean_common, _ = validate_tablet_config_patch(raw.get("common_config") or {})
        raw["common_config"] = clean_common
        for did, dev in raw["devices"].items():
            if isinstance(dev, dict):
                clean_ovr, _ = validate_tablet_config_patch(dev.get("overrides") or {})
                dev["overrides"] = clean_ovr
                restored_rev = _safe_int(dev.get("revision", 0), 0)
                dev["revision"] = min(9999999, max(cur_max_rev + 1, restored_rev + 1))
                dev["updated_at"] = now
        _save_unlocked(raw, snapshot_reason="pre-restore")
        return {
            "sync_token": raw.get("sync_token", ""),
            "common_config": raw.get("common_config", {}),
            "devices": [_format_device_view(raw, did, dev, now) for did, dev in sorted(raw["devices"].items())],
        }


def export_bundle() -> dict:
    with _LOCK:
        return copy.deepcopy(_load_unlocked())


def import_bundle(raw: dict) -> dict:
    if not isinstance(raw, dict) or not isinstance(raw.get("devices"), dict):
        raise ValueError("导入 JSON 缺少 devices 字段")
    clean_common, warnings = validate_tablet_config_patch(raw.get("common_config") or {})
    now = time.time()
    new_devices = {}
    for k, v in raw["devices"].items():
        if not isinstance(v, dict):
            continue
        did = _normalize_device_id(v.get("id") or k)
        clean_ovr, w = validate_tablet_config_patch(v.get("overrides") or {})
        warnings.extend(f"[{did}] {msg}" for msg in w)
        new_devices[did] = {
            "id": did,
            "name": str(v.get("name") or did).strip(),
            "room": str(v.get("room") or "").strip(),
            "use_common": _parse_bool(v.get("use_common", True), True),
            "overrides": clean_ovr,
            "revision": min(9999999, max(1, _safe_int(v.get("revision", 1), 1) + 1)),
            "updated_at": now,
            "last_heartbeat": v.get("last_heartbeat") if isinstance(v.get("last_heartbeat"), dict) else {},
            "pending_commands": [],
        }
    clean_notes = [n for n in (raw.get("family_notes") or []) if isinstance(n, dict) and n.get("id") and n.get("text")]
    with _LOCK:
        cur_store = _load_unlocked()
        tok_raw = raw.get("sync_token")
        resolved_tok = str(tok_raw).strip() if tok_raw is not None else str(cur_store.get("sync_token") or "").strip()
        store = {
            "sync_token": resolved_tok,
            "common_config": clean_common,
            "devices": new_devices,
            "family_notes": clean_notes,
        }
        _save_unlocked(store, snapshot_reason="import")
    return {"devices_count": len(new_devices), "warnings": warnings}


def delete_device_profile(device_id: str) -> bool:
    dev_id = _normalize_device_id(device_id)
    with _LOCK:
        store = _load_unlocked()
        if dev_id not in store["devices"]:
            return False
        del store["devices"][dev_id]
        _save_unlocked(store, snapshot_reason=f"del-{dev_id}")
        return True


# Local-only / device-managed fields stripped or omitted by ServerSyncClient on tablet upload
_TABLET_UPLOAD_EXCLUDED_KEYS = {
    "photoHiddenUrlsJson",
    "photoFavoritesJson",
    "customEventsJson",
    "applianceRulesJson",
    "serverSyncEnabled",
    "serverSyncUrl",
    "serverDeviceId",
    "serverSyncToken",
    "configRevision",
}


def record_upload_from_tablet(device_id: str, name: str, room: str, cfg: dict) -> dict:
    now = time.time()
    dev_id = _normalize_device_id(device_id)
    clean_cfg, _ = validate_tablet_config_patch(cfg if isinstance(cfg, dict) else {})
    for ex_k in _TABLET_UPLOAD_EXCLUDED_KEYS:
        clean_cfg.pop(ex_k, None)
    with _LOCK:
        store = _load_unlocked()
        if not store.get("common_config") and clean_cfg:
            store["common_config"] = copy.deepcopy(clean_cfg)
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
            common_filtered = {
                k: v for k, v in (store.get("common_config") or {}).items()
                if k not in _TABLET_UPLOAD_EXCLUDED_KEYS
            }
            # Preserve any existing local-only overrides if they weren't sent
            prev_local_ovr = {
                k: v for k, v in (existing.get("overrides") or {}).items()
                if k in _TABLET_UPLOAD_EXCLUDED_KEYS
            }
            new_ovr = diff_against_common(clean_cfg, common_filtered)
            new_ovr.update(prev_local_ovr)
            existing["overrides"] = new_ovr
        else:
            existing["overrides"] = copy.deepcopy(clean_cfg)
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
    applied_rev = max(0, _safe_int(payload.get("applied_revision", 0), 0))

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
                "revision": (applied_rev + 1) if has_common else 0,
                "updated_at": now,
                "last_heartbeat": {},
                "pending_commands": [],
            }
            store["devices"][dev_id] = dev

        # Prefer authoritative remote_ip from socket over self-reported IP to prevent SSRF/token leak.
        safe_remote = str(remote_ip or "").strip()
        cand_ip = safe_remote or str(payload.get("ip") or "").strip()
        try:
            ip_obj = ipaddress.ip_address(cand_ip)
            ip_val = str(ip_obj) if not ip_obj.is_loopback else safe_remote
        except ValueError:
            ip_val = safe_remote
        raw_port = _safe_int(payload.get("http_port", 0), 0)
        safe_port = raw_port if raw_port in (0, 18080) else 0
        hb = {
            "at": now,
            "ip": ip_val,
            "http_port": safe_port,
            "model": str(payload.get("model") or "").strip()[:64],
            "app_version": str(payload.get("app_version") or "").strip()[:32],
            "battery_pct": max(-1, min(100, _safe_int(payload.get("battery_pct", -1), -1))),
            "charging": bool(payload.get("charging", False)),
            "applied_revision": applied_rev,
            "current_photo": str(payload.get("current_photo") or "").strip()[:120],
        }
        dev["last_heartbeat"] = hb

        raw_cmds = dev.get("pending_commands") or []
        due_cmds = []
        kept_cmds = []
        for c in raw_cmds:
            age = now - float(c.get("created_at", 0) or 0)
            if age > COMMAND_TTL_SEC:
                continue
            due_cmds.append({"command": c.get("command"), "payload": c.get("payload") or {}, "created_at": c.get("created_at")})
            # Retain unacknowledged commands briefly for retry unless already delivered >= 2 heartbeats
            deliveries = _safe_int(c.get("deliveries", 0), 0) + 1
            if deliveries < 2:
                c_copy = dict(c)
                c_copy["deliveries"] = deliveries
                kept_cmds.append(c_copy)
        dev["pending_commands"] = kept_cmds

        acked_cmds = payload.get("acked_commands") or []
        if isinstance(acked_cmds, list) and acked_cmds:
            ack_ts = {float(a) for a in acked_cmds if isinstance(a, (int, float))}
            if ack_ts:
                dev["pending_commands"] = [c for c in dev["pending_commands"] if float(c.get("created_at", 0) or 0) not in ack_ts]

        server_rev = _safe_int(dev.get("revision", 0), 0)
        config_update = None
        if server_rev > applied_rev:
            config_update = compute_effective_config(store.get("common_config", {}), dev)

        _save_unlocked(store)
        return {
            "ok": True,
            "device_id": dev_id,
            "server_revision": server_rev,
            "config_update": config_update,
            "commands": due_cmds,
            "notes": _active_notes_for(store, device_id=dev_id, now=now),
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
        sync_tok = str(store.get("sync_token", "") or "").strip()
        dev = store["devices"].get(dev_id)
        if not dev:
            raise KeyError(f"未找到设备: {dev_id}")
        hb = dev.get("last_heartbeat") or {}
        ip = str(hb.get("ip") or "").strip()
        port = int(hb.get("http_port", 0) or 0)

    # Try direct instant push if tablet ConfigWebServer port is active
    host_url = f"[{ip}]" if ":" in ip else ip
    if ip and port > 0:
        pushed = _http_post_json(f"http://{host_url}:{port}/api/command", {"command": cmd, "payload": payload_dict}, sync_token=sync_tok, timeout=2.0)
        if pushed.get("ok"):
            return {"ok": True, "mode": "direct_push", "target": f"{host_url}:{port}"}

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


def push_effective_config_to_device(device_view: dict, timeout: float = 1.8) -> dict:
    hb = device_view.get("last_heartbeat") or {}
    ip = str(hb.get("ip") or "").strip()
    port = int(hb.get("http_port", 0) or 0)
    eff = device_view.get("effective_config") or {}
    if not eff:
        return {"pushed": False, "reason": "empty_config"}
    if ip and port > 0:
        with _LOCK:
            sync_tok = str(_load_unlocked().get("sync_token", "") or "").strip()
        host_url = f"[{ip}]" if ":" in ip else ip
        body = copy.deepcopy(eff)
        body["configRevision"] = int(device_view.get("revision", 0) or 0)
        res = _http_post_json(f"http://{host_url}:{port}/api/config", body, sync_token=sync_tok, timeout=timeout)
        if res.get("ok"):
            return {"pushed": True, "mode": "direct_http", "target": f"{host_url}:{port}"}
        return {"pushed": False, "mode": "queued_heartbeat", "reason": res.get("error", "unreachable")}
    return {"pushed": False, "mode": "queued_heartbeat", "reason": "no_active_web_port"}


def push_devices_parallel(device_views: list[dict], timeout: float = 1.5) -> dict:
    if not device_views:
        return {}
    results = {}
    max_workers = min(8, len(device_views))
    with concurrent.futures.ThreadPoolExecutor(max_workers=max_workers) as pool:
        futs = {pool.submit(push_effective_config_to_device, d, timeout): d["id"] for d in device_views}
        for fut, did in futs.items():
            try:
                results[did] = fut.result(timeout=timeout + 1.0)
            except Exception as exc:
                results[did] = {"pushed": False, "reason": str(exc)}
    return results


def _http_post_json(url: str, payload: dict, sync_token: str = "", timeout: float = 2.5) -> dict:
    try:
        raw = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        headers = {"Content-Type": "application/json; charset=utf-8"}
        if sync_token:
            headers["X-FramePad-Sync-Token"] = sync_token
        req = urllib.request.Request(
            url,
            data=raw,
            headers=headers,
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
