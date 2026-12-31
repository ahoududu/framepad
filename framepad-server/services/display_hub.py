#!/usr/bin/env python3
"""Secure server-side aggregation hub for FramePad Web Display (/display/).

All credentials (HAOS Bearer Token, PVE API Token, etc.) stay strictly server-side.
"""
from __future__ import annotations

import base64
import datetime
import hashlib
import json
import os
import re
import socket
import ssl
import struct
import threading
import time
import urllib.parse
import urllib.request
import uuid

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CACHE_DIR = os.path.abspath(
    os.environ.get("FRAMEPAD_CACHE_DIR")
    or os.path.join(BASE_DIR, "cache", "photos")
)
EVENTS_PATH = os.path.join(CACHE_DIR, "web_calendar.json")

_CACHE_LOCK = threading.Lock()
_CACHE: dict[str, tuple[float, dict]] = {}
_EVENTS_LOCK = threading.Lock()

_CONDITION_ZH = {
    "sunny": "晴",
    "clear-night": "晴夜",
    "partlycloudy": "多云",
    "cloudy": "阴",
    "fog": "雾",
    "hail": "冰雹",
    "lightning": "雷电",
    "lightning-rainy": "雷阵雨",
    "pouring": "暴雨",
    "rainy": "雨",
    "snowy": "雪",
    "snowy-rainy": "雨夹雪",
    "windy": "大风",
    "windy-variant": "强风",
    "exceptional": "极端天气",
}

_ALLOWED_SERVICE_DOMAINS = {
    "light", "switch", "climate", "fan", "media_player",
    "cover", "number", "select", "button", "scene", "script",
    "automation", "text", "notify", "persistent_notification",
}
_ALLOWED_SERVICES = {
    "toggle", "turn_on", "turn_off", "trigger",
    "set_temperature", "set_hvac_mode", "set_fan_mode",
    "set_percentage", "press",
    "volume_mute", "volume_set", "media_play_pause", "media_next_track", "media_previous_track",
    "set_value", "select_option", "open_cover", "close_cover", "stop_cover", "create",
}
_ALLOWED_PC_CMDS = {"media_play_pause", "media_next", "media_prev", "volume_mute", "volume_up", "volume_down", "volume_set", "lock_screen", "sleep_pc", "update_now"}
_ENTITY_RE = re.compile(r"^[a-z_][a-z0-9_]*\.[a-z0-9_]+$")


def _cache_get(key: str, ttl: float) -> dict | None:
    now = time.time()
    with _CACHE_LOCK:
        item = _CACHE.get(key)
        if item and (now - item[0]) < ttl:
            return item[1]
    return None


def _cache_set(key: str, payload: dict) -> dict:
    with _CACHE_LOCK:
        _CACHE[key] = (time.time(), payload)
    return payload


def _devices_path() -> str:
    candidates = [
        os.environ.get("FRAMEPAD_DEVICES_PATH") or "",
        os.path.join(os.path.dirname(os.path.dirname(CACHE_DIR)), "config", "devices.json"),
        os.path.join(BASE_DIR, "config", "devices.json"),
    ]
    return next((p for p in candidates if p and os.path.isfile(p)), "")


def _load_merged_config() -> dict:
    p = _devices_path()
    if not p:
        return {}
    try:
        data = json.load(open(p, "r", encoding="utf-8")) or {}
    except Exception:
        return {}
    cc = dict(data.get("common_config") or {})
    devices = data.get("devices") or {}
    # Pick richest device profile overrides as fallback for indoor sensors/topology/pcHost
    picked_ov = {}
    for did, dev in devices.items():
        if not isinstance(dev, dict):
            continue
        ov = dev.get("overrides") or {}
        if ov.get("haosTempEntityId") and not picked_ov.get("haosTempEntityId"):
            picked_ov["haosTempEntityId"] = ov.get("haosTempEntityId")
        if ov.get("haosHumidityEntityId") and not picked_ov.get("haosHumidityEntityId"):
            picked_ov["haosHumidityEntityId"] = ov.get("haosHumidityEntityId")
        if ov.get("powerTopologyJson") and not picked_ov.get("powerTopologyJson"):
            picked_ov["powerTopologyJson"] = ov.get("powerTopologyJson")
        if ov.get("pcHost") and not picked_ov.get("pcHost"):
            picked_ov["pcHost"] = ov.get("pcHost")
            picked_ov["pcPort"] = ov.get("pcPort") or 19800
        if "pveTrustSelfSigned" in ov and "pveTrustSelfSigned" not in picked_ov:
            picked_ov["pveTrustSelfSigned"] = bool(ov.get("pveTrustSelfSigned"))
    merged = {**picked_ov, **cc}
    # Prefer non-empty override values when common_config omits them
    for k in ("haosTempEntityId", "haosHumidityEntityId", "powerTopologyJson"):
        if not merged.get(k) and picked_ov.get(k):
            merged[k] = picked_ov[k]
    if picked_ov.get("pcHost") and not cc.get("pcHost"):
        merged["pcHost"] = picked_ov["pcHost"]
        merged["pcPort"] = picked_ov.get("pcPort") or 19800
    merged["_device_pc_candidates"] = []
    for dev in devices.values():
        ov = (dev.get("overrides") or {}) if isinstance(dev, dict) else {}
        h = str(ov.get("pcHost") or "").strip()
        pt = int(ov.get("pcPort") or 19800)
        if h and (h, pt) not in merged["_device_pc_candidates"]:
            merged["_device_pc_candidates"].append((h, pt))
    if cc.get("pcHost"):
        pair = (str(cc["pcHost"]).strip(), int(cc.get("pcPort") or 19800))
        if pair[0] and pair not in merged["_device_pc_candidates"]:
            merged["_device_pc_candidates"].append(pair)
    return merged


def _haos_req(cfg: dict, path: str, method: str = "GET", payload: dict | None = None, timeout: float = 4.5):
    base = str(cfg.get("haosBaseUrl") or cfg.get("haosUrl") or "").strip().rstrip("/")
    tok = str(cfg.get("haosToken") or "").strip()
    if not (base and tok):
        raise RuntimeError("HAOS not configured")
    url = base + path
    headers = {"Authorization": f"Bearer {tok}", "Accept": "application/json"}
    data = None
    if payload is not None:
        headers["Content-Type"] = "application/json"
        data = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        raw = resp.read()
        return json.loads(raw.decode("utf-8")) if raw else {}


def _safe_float(v) -> float | None:
    try:
        f = float(v)
        if f != f or f in (float("inf"), float("-inf")):
            return None
        return f
    except Exception:
        return None


def _parse_floorplan_yaml(yaml_text: str) -> dict:
    """Minimal dependency-free parser for HAOS picture-elements YAML."""
    if not yaml_text or "elements:" not in yaml_text:
        return {"image": "", "elements": []}
    m_img = re.search(r"^image:\s*(\S+)", yaml_text, re.M)
    bg_img = m_img.group(1).strip().strip("'\"") if m_img else ""
    elements = []
    blocks = re.split(r"(?m)^\s*-\s+type:\s*", yaml_text)
    for blk in blocks[1:]:
        ent_m = re.search(r"(?m)^\s*entity:\s*([a-z0-9_.]+)", blk)
        name_m = re.search(r"(?m)^\s*name:\s*(.+?)\s*$", blk)
        top_m = re.search(r"(?m)^\s*top:\s*([0-9.]+%)", blk)
        left_m = re.search(r"(?m)^\s*left:\s*([0-9.]+%)", blk)
        w_m = re.search(r"(?m)^\s*width:\s*([0-9.]+%)", blk)
        if ent_m and top_m and left_m:
            elements.append({
                "entity_id": ent_m.group(1).strip(),
                "name": (name_m.group(1).strip().strip("'\"") if name_m else ent_m.group(1).split(".")[-1]),
                "top": top_m.group(1),
                "left": left_m.group(1),
                "width": w_m.group(1) if w_m else "6%",
            })
    return {"image": bg_img, "elements": elements}


def get_floorplan_image_bytes() -> tuple[bytes, str] | None:
    cfg = _load_merged_config()
    fp = _parse_floorplan_yaml(str(cfg.get("haosFloorplanYaml") or ""))
    img_url = fp.get("image") or ""
    if not img_url.startswith(("http://", "https://")):
        return None
    cached_key = f"fp_img:{img_url}"
    with _CACHE_LOCK:
        hit = _CACHE.get(cached_key)
        if hit and (time.time() - hit[0]) < 3600:
            return hit[1]["data"], hit[1]["ctype"]
    try:
        req = urllib.request.Request(img_url, headers={"User-Agent": "FramePad-Server"})
        with urllib.request.urlopen(req, timeout=5.0) as resp:
            data = resp.read()
            ctype = resp.headers.get("Content-Type") or "image/png"
        with _CACHE_LOCK:
            _CACHE[cached_key] = (time.time(), {"data": data, "ctype": ctype})
        return data, ctype
    except Exception:
        return None


def get_weather_full(force: bool = False) -> dict:
    if not force:
        hit = _cache_get("weather", 120.0)
        if hit:
            return hit
    cfg = _load_merged_config()
    ent = str(cfg.get("haosWeatherEntityId") or "").strip()
    if not ent:
        return {"ok": False, "error": "haosWeatherEntityId missing"}
    try:
        st = _haos_req(cfg, f"/api/states/{urllib.parse.quote(ent, safe='._-')}", timeout=4.0)
        attrs = st.get("attributes") or {}
        raw_state = str(st.get("state") or "").strip()
        cond_desc = str(attrs.get("condition_desc") or "").strip() or _CONDITION_ZH.get(raw_state, raw_state)
        fname = str(attrs.get("friendly_name") or "").strip()
        city = fname.replace("天气", "").strip().split()[0] if fname else ent.split(".")[-1]

        def _read_num(eid: str) -> float | None:
            if not eid:
                return None
            try:
                o = _haos_req(cfg, f"/api/states/{urllib.parse.quote(eid, safe='._-')}", timeout=2.2)
                return _safe_float(o.get("state"))
            except Exception:
                return None

        outdoor_temp = _read_num(str(cfg.get("haosOutdoorTempEntityId") or ""))
        indoor_temp = _read_num(str(cfg.get("haosTempEntityId") or ""))
        indoor_hum = _read_num(str(cfg.get("haosHumidityEntityId") or ""))

        today_str = datetime.date.today().isoformat()
        forecast_out = []
        raw_fc = attrs.get("forecast")
        if isinstance(raw_fc, list):
            # Fix Caiyun HAOS year-rollover bug (e.g. 2026-12-31 -> 2026-01-01 instead of 2027-01-01)
            prev_dt = ""
            year_bump = 0
            for fitem in raw_fc:
                if not isinstance(fitem, dict):
                    continue
                dt_raw = str(fitem.get("datetime") or "")[:10]
                if len(dt_raw) == 10 and dt_raw[4] == "-" and dt_raw[7] == "-":
                    if prev_dt and dt_raw[5:7] == "01" and prev_dt[5:7] == "12" and dt_raw[:4] == prev_dt[:4]:
                        year_bump += 1
                    prev_dt = dt_raw
                    if year_bump > 0:
                        dt_raw = f"{int(dt_raw[:4]) + year_bump}{dt_raw[4:]}"
                if dt_raw and dt_raw < today_str:
                    continue
                fs = str(fitem.get("condition") or "").strip()
                hi = fitem.get("temperature") if fitem.get("temperature") is not None else fitem.get("native_temperature")
                lo = fitem.get("templow") if fitem.get("templow") is not None else fitem.get("native_templow")
                forecast_out.append({
                    "date": dt_raw,
                    "state": fs,
                    "condition": _CONDITION_ZH.get(fs, fs),
                    "high": hi,
                    "low": lo,
                    "humidity": fitem.get("humidity"),
                    "precip": fitem.get("native_precipitation") if fitem.get("native_precipitation") is not None else fitem.get("precipitation"),
                    "wind_bearing": fitem.get("wind_bearing"),
                })
                if len(forecast_out) >= 7:
                    break

        dressing_tip = attrs.get("forecast_hourly") if isinstance(attrs.get("forecast_hourly"), str) else ""
        hourly_out = []
        hourly_source = "haos"
        raw_hr = attrs.get("hourly_temperature")
        if not isinstance(raw_hr, list) and isinstance(attrs.get("forecast_hourly"), list):
            raw_hr = attrs.get("forecast_hourly")
        if isinstance(raw_hr, list):
            sky_list = attrs.get("hourly_skycon") if isinstance(attrs.get("hourly_skycon"), list) else []
            prc_list = attrs.get("hourly_precipitation") if isinstance(attrs.get("hourly_precipitation"), list) else []
            for idx_h, hitem in enumerate(raw_hr[:24]):
                if isinstance(hitem, dict):
                    dt_h = str(hitem.get("datetime") or "")
                    t_label = dt_h[11:16] if len(dt_h) >= 16 else dt_h
                    hv = hitem.get("temperature") if hitem.get("temperature") is not None else hitem.get("value")
                    hs = str(hitem.get("condition") or hitem.get("skycon") or "")
                    if not hs and idx_h < len(sky_list) and isinstance(sky_list[idx_h], dict):
                        hs = str(sky_list[idx_h].get("value") or "")
                    hp = hitem.get("precipitation")
                    if hp is None and idx_h < len(prc_list) and isinstance(prc_list[idx_h], dict):
                        hp = prc_list[idx_h].get("value")
                    hourly_out.append({
                        "time": t_label,
                        "temp": _safe_float(hv),
                        "humidity": _safe_float(hitem.get("humidity")),
                        "precip": _safe_float(hp),
                        "condition": _CONDITION_ZH.get(hs, _CONDITION_ZH.get(hs.lower(), hs)),
                    })

        # Fallback: Caiyun HAOS integration sometimes returns only 1 hourly slot.
        # Supplement with free zero-key Open-Meteo 24h forecast using HAOS zone.home coordinates.
        if len(hourly_out) < 3:
            om_hr = _cache_get("om_hourly", 1200.0)
            if not om_hr:
                try:
                    ll = _cache_get("zone_home_ll", 86400.0)
                    if not ll:
                        zh = _haos_req(cfg, "/api/states/zone.home", timeout=2.5)
                        za = zh.get("attributes") or {}
                        if za.get("latitude") is not None and za.get("longitude") is not None:
                            ll = _cache_set("zone_home_ll", {"lat": float(za["latitude"]), "lon": float(za["longitude"])})
                    if ll and "lat" in ll and "lon" in ll:
                        om_url = (
                            f"https://api.open-meteo.com/v1/forecast?latitude={ll['lat']}&longitude={ll['lon']}"
                            "&hourly=temperature_2m,relative_humidity_2m,precipitation,weather_code"
                            "&timezone=Asia%2FShanghai&forecast_hours=24"
                        )
                        om_raw = json.loads(urllib.request.urlopen(om_url, timeout=4.5).read().decode("utf-8"))
                        oh = om_raw.get("hourly") or {}
                        times = oh.get("time") or []
                        temps = oh.get("temperature_2m") or []
                        hums = oh.get("relative_humidity_2m") or []
                        prcs = oh.get("precipitation") or []
                        codes = oh.get("weather_code") or []
                        wmo_zh = {
                            0: "晴", 1: "大部晴朗", 2: "多云", 3: "阴",
                            45: "雾", 48: "冻雾", 51: "毛毛雨", 53: "小雨", 55: "小雨",
                            56: "冻雨", 57: "冻雨", 61: "小雨", 63: "中雨", 65: "大雨",
                            66: "冻雨", 67: "冻雨", 71: "小雪", 73: "中雪", 75: "大雪",
                            77: "米雪", 80: "阵雨", 81: "阵雨", 82: "强阵雨",
                            85: "阵雪", 86: "强阵雪", 95: "雷阵雨", 96: "雷阵雨", 99: "雷暴",
                        }
                        parsed = []
                        for i_t, t_iso in enumerate(times[:24]):
                            wc = int(codes[i_t]) if i_t < len(codes) and codes[i_t] is not None else -1
                            parsed.append({
                                "time": str(t_iso)[11:16] if len(str(t_iso)) >= 16 else str(t_iso),
                                "temp": _safe_float(temps[i_t]) if i_t < len(temps) else None,
                                "humidity": _safe_float(hums[i_t]) if i_t < len(hums) else None,
                                "precip": _safe_float(prcs[i_t]) if i_t < len(prcs) else None,
                                "condition": wmo_zh.get(wc, "多云"),
                            })
                        if len(parsed) >= 3:
                            om_hr = _cache_set("om_hourly", {"items": parsed})
                except Exception:
                    om_hr = _cache_get("om_hourly", 86400.0)
            if om_hr and om_hr.get("items"):
                hourly_out = om_hr["items"]
                hourly_source = "open-meteo"

        alert_raw = attrs.get("forecast_alert")
        alerts = []
        if isinstance(alert_raw, dict) and isinstance(alert_raw.get("content"), list):
            for al in alert_raw["content"][:3]:
                if isinstance(al, dict):
                    alerts.append(str(al.get("title") or al.get("description") or "").strip())
        elif isinstance(alert_raw, list):
            for al in alert_raw[:3]:
                if isinstance(al, dict):
                    alerts.append(str(al.get("title") or al.get("description") or "").strip())
        alerts = [a for a in alerts if a]

        indexes = []
        raw_idx = attrs.get("indexes_short") or attrs.get("indexes")
        if isinstance(raw_idx, list):
            for ix in raw_idx[:6]:
                if isinstance(ix, dict):
                    indexes.append({"name": str(ix.get("name") or ix.get("label") or ""), "desc": str(ix.get("desc") or ix.get("value") or "")})
        elif isinstance(raw_idx, dict):
            for k, v in list(raw_idx.items())[:6]:
                indexes.append({"name": str(k), "desc": str(v)})

        payload = {
            "ok": True,
            "city": city,
            "state": raw_state,
            "condition": cond_desc,
            "temperature": attrs.get("temperature"),
            "temp_high": attrs.get("temphigh"),
            "temp_low": attrs.get("templow"),
            "humidity": attrs.get("humidity"),
            "wind_speed": attrs.get("wind_speed"),
            "wind_bearing": attrs.get("wind_bearing"),
            "visibility": attrs.get("visibility"),
            "pressure": attrs.get("pressure"),
            "aqi": attrs.get("aqi"),
            "minutely": str(attrs.get("forecast_minutely") or "").strip(),
            "alerts": alerts,
            "keypoint": str(attrs.get("forecast_keypoint") or "").strip(),
            "dressing_tip": str(dressing_tip or "").strip(),
            "outdoor_temp": outdoor_temp,
            "indoor_temp": indoor_temp,
            "indoor_humidity": indoor_hum,
            "forecast": forecast_out,
            "hourly": hourly_out,
            "hourly_source": hourly_source,
            "indexes": indexes,
            "updated_at": int(time.time()),
        }
        return _cache_set("weather", payload)
    except Exception as exc:
        stale = _cache_get("weather", 86400.0)
        if stale:
            return {**stale, "stale": True}
        return {"ok": False, "error": type(exc).__name__}


def get_temp_history(hours: int = 24) -> dict:
    hours = max(6, min(72, int(hours or 24)))
    key = f"hist:{hours}"
    hit = _cache_get(key, 180.0)
    if hit:
        return hit
    cfg = _load_merged_config()
    in_t = str(cfg.get("haosTempEntityId") or "").strip()
    in_h = str(cfg.get("haosHumidityEntityId") or "").strip()
    out_t = str(cfg.get("haosOutdoorTempEntityId") or "").strip()
    eids = [e for e in (in_t, in_h, out_t) if e]
    if not eids:
        return {"ok": False, "error": "no temp/humidity entities configured"}
    try:
        now = datetime.datetime.now(datetime.timezone.utc)
        start = now - datetime.timedelta(hours=hours)
        qs = urllib.parse.urlencode({
            "filter_entity_id": ",".join(eids),
            "end_time": now.strftime("%Y-%m-%dT%H:%M:%SZ"),
            "minimal_response": "1",
        })
        path = f"/api/history/period/{start.strftime('%Y-%m-%dT%H:%M:%SZ')}?{qs}"
        raw = _haos_req(cfg, path, timeout=8.0)

        def _downsample(arr: list, max_pts: int = 72) -> list[dict]:
            pts = []
            for item in arr:
                v = _safe_float(item.get("state"))
                ts = str(item.get("last_changed") or item.get("last_updated") or "")
                if v is not None and ts:
                    pts.append({"t": ts, "v": round(v, 1)})
            if len(pts) <= max_pts:
                return pts
            step = len(pts) / float(max_pts)
            return [pts[int(i * step)] for i in range(max_pts)]

        series = {"indoor_temp": [], "indoor_humidity": [], "outdoor_temp": []}
        if isinstance(raw, list):
            for grp in raw:
                if not grp or not isinstance(grp, list):
                    continue
                eid = str(grp[0].get("entity_id") or "")
                ds = _downsample(grp)
                if eid == in_t:
                    series["indoor_temp"] = ds
                elif eid == in_h:
                    series["indoor_humidity"] = ds
                elif eid == out_t:
                    series["outdoor_temp"] = ds
        return _cache_set(key, {"ok": True, "hours": hours, **series, "updated_at": int(time.time())})
    except Exception as exc:
        return {"ok": False, "error": str(exc)}


def _clean_sensor_name(name: str) -> str:
    s = str(name or "").strip()
    s = re.sub(r"\s*[（(]?\s*电功率[，,（(][^）)]*[）)]?.*$", "", s)
    s = re.sub(r"\s*状态[，,]\s*true[:：].*$", "", s, flags=re.I)
    s = re.sub(r"([\s·]*(电功率|功耗参数|时间水印|功率))+$", "", s)
    s = re.sub(r"\s{2,}", " ", s)
    # Collapse trailing repeated tokens like "开关 开关" or "移动侦测 移动侦测"
    s = re.sub(r"(\S+)\s+(?:开关状态|开关|按键|\1)$", lambda m: m.group(1), s)
    s = re.sub(r"\s+(?:light|switch|灯)$", "", s, flags=re.I) if len(s) > 4 else s
    s = re.sub(r"\s+空调$", "", s)
    return s.strip() or str(name or "")


def _dedup_norm_key(name: str) -> str:
    k = str(name or "").lower()
    k = re.sub(r"(开关状态|开关|按键|电源|电功率|功耗参数|功率|空调|空气净化器|移动侦测|light|switch|lamp|灯)", "", k)
    k = re.sub(r"[\s()（）_·\-]+", "", k)
    return k or str(name or "").lower()


def _is_indicator_noise(eid: str, name: str) -> bool:
    return bool(re.search(
        r"(指示灯|indicator|时间水印|按键音|提示音|蜂鸣器|童锁灯|status_light|power_indicator|物理控制锁|自定义功率保护|arp_filter|stream\s*control|启用侦测|ai检测|声音检测|人形检测|宠物检测|哭声检测|辅热功能|干燥功能|低电量推送|灶具开启时长提醒|自动换气消息提醒|定时结束提醒)",
        f"{eid} {name}", re.I,
    ))


def _build_appliance_details(by_id: dict[str, dict]) -> dict:
    def _val(eid: str):
        s = by_id.get(eid)
        return str(s.get("state")) if isinstance(s, dict) else None

    def _opts(eid: str) -> list[str]:
        s = by_id.get(eid)
        if not isinstance(s, dict):
            return []
        o = (s.get("attributes") or {}).get("options")
        return [str(x) for x in o] if isinstance(o, list) else []

    def _find(pat: str):
        rx = re.compile(pat, re.I)
        return [(eid, s) for eid, s in by_id.items() if rx.search(eid)]

    # Haier Water Heater
    heater = {
        "present": any("haier_" in k for k in by_id),
        "target_temp_eid": "number.haier_4448ff64138d_targettemp",
        "target_temp": _safe_float(_val("number.haier_4448ff64138d_targettemp")),
        "out_water_temp": _safe_float(_val("sensor.haier_4448ff64138d_outwatertemp")),
        "in_water_temp": _safe_float(_val("sensor.haier_4448ff64138d_inwatertemp")),
        "fire_pct": _val("sensor.haier_4448ff64138d_fire") or _val("sensor.haier_4448ff64138d_burnpower") or "0",
        "scour_mode_eid": "select.haier_4448ff64138d_scourstate",
        "scour_mode": _val("select.haier_4448ff64138d_scourstate") or "",
        "scour_options": _opts("select.haier_4448ff64138d_scourstate"),
        "pressure_eid": "select.haier_4448ff64138d_pressurizemode",
        "pressure_mode": _val("select.haier_4448ff64138d_pressurizemode") or "",
        "pressure_options": _opts("select.haier_4448ff64138d_pressurizemode"),
        "curve_eid": "select.haier_4448ff64138d_targetcurveid",
        "curve_mode": _val("select.haier_4448ff64138d_targetcurveid") or "",
        "curve_options": _opts("select.haier_4448ff64138d_targetcurveid"),
    }
    # Auto-locate Haier power switch & gas/water totals
    for eid, s in _find(r"haier_"):
        if eid.startswith("switch.") and ("power" in eid or "onoff" in eid or "switch" in eid):
            heater["power_sw_eid"] = eid
            heater["power_on"] = str(s.get("state")) == "on"
        if eid.startswith("sensor.") and ("gas" in eid.lower() or "totalgas" in eid.lower()):
            heater["total_gas"] = f"{s.get('state')} {(s.get('attributes') or {}).get('unit_of_measurement', '')}".strip()
        if eid.startswith("sensor.") and ("totalwater" in eid.lower() or "waterflux" in eid.lower()):
            heater["total_water"] = f"{s.get('state')} {(s.get('attributes') or {}).get('unit_of_measurement', '')}".strip()
        if eid.startswith("sensor.") and ("fire" in eid.lower() or "burn" in eid.lower()):
            heater["fire_pct"] = str(s.get("state"))

    washer = {
        "present": "sensor.mibx2_t24_aeba_washer" in by_id,
        "state": _val("sensor.mibx2_t24_aeba_washer") or "off",
        "wash_time": _val("number.mibx2_t24_aeba_wash_time"),
        "wash_time_eid": "number.mibx2_t24_aeba_wash_time",
        "washed_times": _val("sensor.mibx2_cn_2276398946_t24_has_washed_times_p_2_13"),
        "wash_level": _val("select.mibx2_cn_2276398946_t24_wash_level_p_2_46"),
        "start_eid": "button.mibx2_t24_aeba_start_wash",
        "stop_eid": "button.mibx2_t24_aeba_stop_washing",
    }

    bath_switches = []
    for eid, nm in (
        ("switch.zinguo_b5m_3d31_switch_status", "浴霸总控"),
        ("light.zinguo_b5m_3d31_switch_status", "照明灯"),
        ("switch.zinguo_b5m_3d31_heating", "暖风 1"),
        ("switch.zinguo_b5m_3d31_heating_2", "暖风 2"),
        ("switch.zinguo_b5m_3d31_blow", "吹风"),
        ("switch.zinguo_b5m_3d31_ventilation", "换气"),
    ):
        if eid in by_id:
            bath_switches.append({"entity_id": eid, "name": nm, "state": _val(eid) or "off", "domain": eid.split(".")[0]})
    bath = {
        "present": bool(bath_switches),
        "temperature": _safe_float(_val("sensor.zinguo_b5m_3d31_temperature")),
        "switches": bath_switches,
    }

    hood_switches = []
    for eid, nm in (
        ("switch.cykj_jyj22_27bc_hood_stove_switch", "烟灶联动"),
        ("switch.cykj_jyj22_27bc_power_off_delay", "关机延时"),
        ("switch.cykj_jyj22_27bc_pose_recog_switch", "手势感应"),
    ):
        if eid in by_id:
            hood_switches.append({"entity_id": eid, "name": nm, "state": _val(eid) or "off", "domain": "switch"})
    hood = {
        "present": "sensor.cykj_jyj22_27bc_pm25_density" in by_id or bool(hood_switches),
        "pm25": _safe_float(_val("sensor.cykj_jyj22_27bc_pm25_density")),
        "left_stove": _val("sensor.cykj_jyj22_27bc_left_stove_level") or "close",
        "right_stove": _val("sensor.cykj_jyj22_27bc_right_stove_level") or "close",
        "left_timer": _val("sensor.cykj_jyj22_27bc_left_stove_timer") or "0",
        "right_timer": _val("sensor.cykj_jyj22_27bc_right_stove_timer") or "0",
        "switches": hood_switches,
    }

    return {"heater": heater, "washer": washer, "bath": bath, "hood": hood}


def get_haos_overview() -> dict:
    hit = _cache_get("haos_ov", 6.0)
    if hit:
        return hit
    cfg = _load_merged_config()
    try:
        states = _haos_req(cfg, "/api/states", timeout=6.0)
        by_id = {s["entity_id"]: s for s in states if isinstance(s, dict) and s.get("entity_id")}

        def _pack(s: dict) -> dict:
            a = s.get("attributes") or {}
            eid = s["entity_id"]
            dom = eid.split(".", 1)[0]
            return {
                "entity_id": eid,
                "domain": dom,
                "name": _clean_sensor_name(a.get("friendly_name") or eid.split(".", 1)[-1]),
                "state": str(s.get("state") or ""),
                "unit": str(a.get("unit_of_measurement") or ""),
                "brightness": a.get("brightness"),
                "current_temperature": a.get("current_temperature"),
                "temperature": a.get("temperature"),
                "min_temp": a.get("min_temp"),
                "max_temp": a.get("max_temp"),
                "hvac_modes": a.get("hvac_modes"),
                "percentage": a.get("percentage"),
            }

        def _dedup_entities(items: list[dict]) -> list[dict]:
            best: dict[str, dict] = {}
            for it in items:
                key = _dedup_norm_key(it["name"])
                prev = best.get(key)
                if prev is None:
                    best[key] = it
                    continue
                def _score(x: dict) -> int:
                    sc = 0
                    if x["state"] not in ("unavailable", "unknown"): sc += 10
                    if x.get("current_temperature") is not None: sc += 5
                    if x["state"] == "on": sc += 2
                    if "ir_" not in x["entity_id"].lower(): sc += 3
                    if len(x["name"]) < 16: sc += 1
                    return sc
                if _score(it) > _score(prev):
                    best[key] = it
            return list(best.values())

        lights, switches, climates, fans, media, appliances, speakers, cameras, scenes = [], [], [], [], [], [], [], [], []
        app_kw = re.compile(r"(haier|zinguo|mibx2|cykj_jyj|printer|hannto)", re.I)

        for s in states:
            if not isinstance(s, dict):
                continue
            eid = str(s.get("entity_id") or "")
            if not eid:
                continue
            dom = eid.split(".", 1)[0]
            st_val = str(s.get("state") or "")
            raw_fn = str((s.get("attributes") or {}).get("friendly_name") or "")
            if dom == "camera":
                cameras.append({"entity_id": eid, "name": _clean_sensor_name(raw_fn or eid.split(".")[-1]), "state": st_val})
                continue
            if dom == "text" and re.search(r"(play_text|speak|execute_text_directive|xiaoai)", f"{eid} {raw_fn}", re.I):
                speakers.append({"entity_id": eid, "name": _clean_sensor_name(raw_fn or eid.split(".")[-1]), "is_directive": "directive" in eid.lower()})
                continue
            if dom in ("scene", "script", "automation"):
                scenes.append({"entity_id": eid, "domain": dom, "name": _clean_sensor_name(raw_fn or eid.split(".")[-1]), "state": st_val})
                continue
            if st_val in ("unavailable", "unknown"):
                continue
            if _is_indicator_noise(eid, raw_fn):
                continue
            item = _pack(s)
            if dom == "light":
                br = item.get("brightness")
                item["brightness_pct"] = round(float(br) * 100 / 255) if br is not None else None
                lights.append(item)
            elif dom == "switch":
                if app_kw.search(eid):
                    appliances.append(item)
                else:
                    switches.append(item)
            elif dom == "climate":
                climates.append(item)
            elif dom == "fan":
                fans.append(item)
            elif dom == "media_player":
                media.append(item)

        lights = _dedup_entities(lights)
        switches = _dedup_entities(switches)
        climates = _dedup_entities(climates)
        fans = _dedup_entities(fans)
        media = _dedup_entities(media)
        appliances = _dedup_entities(appliances)

        fp = _parse_floorplan_yaml(str(cfg.get("haosFloorplanYaml") or ""))
        for el in fp["elements"]:
            st_obj = by_id.get(el["entity_id"])
            el["state"] = str(st_obj.get("state") or "unknown") if st_obj else "unknown"
            el["on"] = el["state"] == "on"

        payload = {
            "ok": True,
            "lights": sorted(lights, key=lambda x: (0 if x["state"] == "on" else 1, x["name"]))[:80],
            "switches": sorted(switches, key=lambda x: (0 if x["state"] == "on" else 1, x["name"]))[:80],
            "climates": sorted(climates, key=lambda x: x["name"])[:16],
            "fans": sorted(fans, key=lambda x: x["name"])[:20],
            "media_players": sorted(media, key=lambda x: x["name"])[:20],
            "appliances": sorted(appliances, key=lambda x: x["name"])[:40],
            "speakers": speakers[:12],
            "cameras": cameras[:12],
            "scenes": sorted(scenes, key=lambda x: x["name"])[:40],
            "details": _build_appliance_details(by_id),
            "floorplan": {
                "has_image": bool(fp["image"]),
                "elements": fp["elements"],
            },
            "updated_at": int(time.time()),
        }
        return _cache_set("haos_ov", payload)
    except Exception as exc:
        return {"ok": False, "error": str(exc)}


def call_haos_service(domain: str, service: str, entity_id: str, extra: dict | None = None) -> dict:
    domain = str(domain or "").strip().lower()
    service = str(service or "").strip().lower()
    entity_id = str(entity_id or "").strip()
    if domain not in _ALLOWED_SERVICE_DOMAINS:
        return {"ok": False, "error": f"domain not allowed: {domain}"}
    if service not in _ALLOWED_SERVICES:
        return {"ok": False, "error": f"service not allowed: {service}"}
    if not _ENTITY_RE.match(entity_id):
        return {"ok": False, "error": "invalid entity_id"}
    payload = {"entity_id": entity_id}
    if isinstance(extra, dict):
        for k in ("temperature", "hvac_mode", "fan_mode", "percentage", "brightness", "brightness_pct", "value", "option", "is_volume_muted", "volume_level"):
            if k in extra:
                payload[k] = extra[k]
    cfg = _load_merged_config()
    try:
        _haos_req(cfg, f"/api/services/{domain}/{service}", method="POST", payload=payload, timeout=5.0)
        with _CACHE_LOCK:
            _CACHE.pop("haos_ov", None)
        return {"ok": True, "entity_id": entity_id, "service": f"{domain}.{service}"}
    except Exception as exc:
        return {"ok": False, "error": str(exc)}


def _energy_switch_match(power_eid: str, power_name: str, all_switches: dict[str, dict]) -> dict | None:
    prefix = power_eid.split(".", 1)[-1].split("_electric_power")[0].split("_power")[0]
    for sw_eid, sw in all_switches.items():
        sw_obj = sw_eid.split(".", 1)[-1]
        if len(prefix) >= 8 and (sw_obj == prefix or sw_obj.startswith(prefix + "_")):
            return {"entity_id": sw_eid, "on": str(sw.get("state")) == "on"}
    nm_key = _dedup_norm_key(power_name)
    if len(nm_key) >= 2:
        for sw_eid, sw in all_switches.items():
            snm = _dedup_norm_key(str((sw.get("attributes") or {}).get("friendly_name") or ""))
            if snm and snm == nm_key:
                return {"entity_id": sw_eid, "on": str(sw.get("state")) == "on"}
    return None


def get_energy_summary() -> dict:
    hit = _cache_get("energy", 15.0)
    if hit:
        return hit
    cfg = _load_merged_config()
    try:
        states = _haos_req(cfg, "/api/states", timeout=6.0)
        topo_raw = cfg.get("powerTopologyJson") or "{}"
        topo = json.loads(topo_raw) if isinstance(topo_raw, str) else (topo_raw if isinstance(topo_raw, dict) else {})
        parents_map: dict[str, str] = dict(topo.get("parents") or {})
        excluded_set: set[str] = set(str(x) for x in (topo.get("excluded") or []))

        all_switches = {
            str(s.get("entity_id")): s
            for s in states
            if isinstance(s, dict) and str(s.get("entity_id") or "").startswith(("switch.", "light.", "fan.", "climate."))
            and str(s.get("state") or "") not in ("unavailable", "unknown")
        }

        yesterday_kwh = None
        month_kwh = None
        year_kwh = None
        sockets = []
        power_by_id: dict[str, float] = {}

        for s in states:
            eid = str(s.get("entity_id") or "")
            if not eid.startswith("sensor."):
                continue
            attrs = s.get("attributes") or {}
            val = _safe_float(s.get("state"))
            if val is None:
                continue
            low = eid.lower()
            unit = str(attrs.get("unit_of_measurement") or "")
            if "last_electricity_usage" in low:
                yesterday_kwh = round(val, 2)
            elif "month_electricity_usage" in low:
                month_kwh = round(val, 2)
            elif "yearly_electricity_usage" in low:
                year_kwh = round(val, 2)
            if (attrs.get("device_class") == "power" or unit.upper() == "W") and ("electric_power" in low or "power" in low):
                if 0 <= val <= 15000:
                    clean_nm = _clean_sensor_name(attrs.get("friendly_name") or eid.split(".", 1)[-1])
                    power_by_id[eid] = round(val, 1)
                    sw_match = _energy_switch_match(eid, clean_nm, all_switches)
                    sockets.append({
                        "entity_id": eid,
                        "name": clean_nm,
                        "power_w": round(val, 1),
                        "parent_entity_id": parents_map.get(eid, ""),
                        "is_excluded": eid in excluded_set,
                        "switch_eid": sw_match["entity_id"] if sw_match else "",
                        "switch_on": sw_match["on"] if sw_match else False,
                    })

        # Deduplicate duplicate HAOS integrations exposing the same physical plug name
        # Prefer entries that appear in parents/excluded topology so user rules always win!
        uniq_by_name: dict[str, dict] = {}
        for sk in sockets:
            nk = _dedup_norm_key(sk["name"])
            prev = uniq_by_name.get(nk)
            def _tscore(x: dict) -> int:
                sc = 0
                if x["entity_id"] in parents_map or x["entity_id"] in excluded_set: sc += 20
                if x["entity_id"] in parents_map.values(): sc += 15
                if x["switch_eid"]: sc += 5
                return sc
            if prev is None or _tscore(sk) > _tscore(prev) or (_tscore(sk) == _tscore(prev) and sk["power_w"] > prev["power_w"]):
                uniq_by_name[nk] = sk
        dedup_sockets = list(uniq_by_name.values())
        name_by_id = {sk["entity_id"]: sk["name"] for sk in dedup_sockets}
        valid_ids = set(name_by_id.keys())

        # Compute children aggregations matching Android HaosClient.kt buildEnergySummary
        children_watts: dict[str, float] = {}
        children_count: dict[str, int] = {}
        raw_sum = 0.0
        net_total = 0.0
        for sk in dedup_sockets:
            eid = sk["entity_id"]
            if sk["is_excluded"]:
                sk["dedup_excluded"] = True
                sk["parent_name"] = None
                continue
            raw_sum += sk["power_w"]
            # Walk up past any excluded parent
            cand = sk["parent_entity_id"]
            seen = {eid}
            while cand and cand in excluded_set and cand not in seen:
                seen.add(cand)
                cand = parents_map.get(cand, "")
            if cand and cand in valid_ids and cand != eid:
                sk["parent_entity_id"] = cand
                sk["parent_name"] = name_by_id.get(cand)
                sk["dedup_excluded"] = True
                children_watts[cand] = round(children_watts.get(cand, 0.0) + sk["power_w"], 1)
                children_count[cand] = children_count.get(cand, 0) + 1
            else:
                sk["parent_entity_id"] = ""
                sk["parent_name"] = None
                sk["dedup_excluded"] = False
                net_total += sk["power_w"]

        for sk in dedup_sockets:
            cnt = children_count.get(sk["entity_id"], 0)
            cw = children_watts.get(sk["entity_id"], 0.0)
            sk["children_count"] = cnt
            sk["children_watts"] = cw
            sk["unaccounted_watts"] = round(max(0.0, sk["power_w"] - cw), 1) if cnt > 0 else None

        dedup_sockets.sort(key=lambda x: (1 if x["is_excluded"] else 0, -x["power_w"]))
        dedup_watts = round(max(0.0, raw_sum - net_total), 1)

        # State Grid real peak/valley/tier data
        by_id = {s.get("entity_id"): s.get("state") for s in states if isinstance(s, dict)}
        grid = {
            "tier": str(by_id.get("sensor.template_state_grid_7657_dangqian_jieti") or ""),
            "tier1_rem_kwh": _safe_float(by_id.get("sensor.template_state_grid_7657_diyi_jieti_yuliang")),
            "tier2_rem_kwh": _safe_float(by_id.get("sensor.template_state_grid_7657_dier_jieti_yuliang")),
            "peak_price": _safe_float(by_id.get("sensor.template_state_grid_7657_feng_dianjia")),
            "valley_price": _safe_float(by_id.get("sensor.template_state_grid_7657_gu_dianjia")),
            "peak_cost": _safe_float(by_id.get("sensor.template_state_grid_7657_fengdian_yuji_feiyong")),
            "valley_cost": _safe_float(by_id.get("sensor.template_state_grid_7657_gudian_yuji_feiyong")),
            "month_cost": _safe_float(by_id.get("sensor.template_state_grid_7657_benyue_yueji_feiyong")),
            "balance": _safe_float(by_id.get("sensor.electricity_charge_balance_7657")),
        }
        est_month_cost = grid["month_cost"] if grid["month_cost"] is not None else (round(month_kwh * 0.5583, 1) if month_kwh is not None else None)
        est_year_cost = round(year_kwh * 0.5583, 1) if year_kwh is not None else None
        return _cache_set("energy", {
            "ok": True,
            "total_power_w": round(net_total, 1),
            "raw_sum_w": round(raw_sum, 1),
            "deduplicated_w": dedup_watts,
            "yesterday_kwh": yesterday_kwh,
            "month_kwh": month_kwh,
            "year_kwh": year_kwh,
            "est_month_cost": est_month_cost,
            "est_year_cost": est_year_cost,
            "grid": grid,
            "topology": {"parents": parents_map, "excluded": sorted(excluded_set)},
            "sockets": dedup_sockets[:40],
            "updated_at": int(time.time()),
        })
    except Exception as exc:
        return {"ok": False, "error": str(exc)}


def save_power_topology(body: dict) -> dict:
    """Persist PowerTopologyConfig (parents/excluded) back into devices.json shared with Android."""
    p = _devices_path()
    if not p or not os.path.isfile(p):
        return {"ok": False, "error": "devices.json not found"}
    parents_in = body.get("parents") if isinstance(body.get("parents"), dict) else {}
    excluded_in = body.get("excluded") if isinstance(body.get("excluded"), list) else []
    clean_parents = {
        str(k).strip(): str(v).strip()
        for k, v in parents_in.items()
        if _ENTITY_RE.match(str(k).strip()) and _ENTITY_RE.match(str(v).strip()) and str(k).strip() != str(v).strip()
    }
    clean_excluded = sorted({str(x).strip() for x in excluded_in if _ENTITY_RE.match(str(x).strip())})
    for ex in clean_excluded:
        clean_parents.pop(ex, None)
    topo_json = json.dumps({"parents": clean_parents, "excluded": clean_excluded}, ensure_ascii=False)
    try:
        with open(p, "r", encoding="utf-8") as f:
            store = json.load(f) or {}
        cc = store.setdefault("common_config", {})
        cc["powerTopologyJson"] = topo_json
        for dev in (store.get("devices") or {}).values():
            if isinstance(dev, dict):
                ov = dev.setdefault("overrides", {})
                if "powerTopologyJson" in ov:
                    ov["powerTopologyJson"] = topo_json
        tmp = f"{p}.{os.getpid()}.tmp"
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(store, f, ensure_ascii=False, indent=2)
            f.write("\n")
        os.replace(tmp, p)
        with _CACHE_LOCK:
            _CACHE.pop("energy", None)
        return get_energy_summary()
    except Exception as exc:
        return {"ok": False, "error": str(exc)}


def get_pve_status() -> dict:
    hit = _cache_get("pve", 12.0)
    if hit:
        return hit
    cfg = _load_merged_config()
    base = str(cfg.get("pveBaseUrl") or "").strip().rstrip("/")
    tok = str(cfg.get("pveToken") or "").strip()
    nodes_raw = str(cfg.get("pveNode") or "").strip()
    if not (base and tok and nodes_raw):
        return {"ok": False, "error": "PVE not configured"}
    ctx = ssl.create_default_context()
    if bool(cfg.get("pveTrustSelfSigned", True)):
        ctx.check_hostname = False
        ctx.verify_mode = ssl.CERT_NONE
    hdr = {"Authorization": f"PVEAPIToken={tok}", "Accept": "application/json"}

    def _pve_get(path: str):
        req = urllib.request.Request(base + path, headers=hdr)
        with urllib.request.urlopen(req, timeout=4.0, context=ctx) as r:
            return (json.loads(r.read().decode("utf-8")) or {}).get("data")

    nodes_out = []
    for node in [n.strip() for n in nodes_raw.split(",") if n.strip()][:6]:
        try:
            st = _pve_get(f"/api2/json/nodes/{urllib.parse.quote(node)}/status") or {}
            mem = st.get("memory") or {}
            cpu_pct = round(float(st.get("cpu") or 0) * 100.0, 1)
            mem_used = int(mem.get("used") or 0)
            mem_total = int(mem.get("total") or 0)
            mem_pct = round(mem_used * 100.0 / mem_total, 1) if mem_total else 0.0
            guests = []
            for gtype in ("qemu", "lxc"):
                try:
                    for g in (_pve_get(f"/api2/json/nodes/{urllib.parse.quote(node)}/{gtype}") or []):
                        guests.append({
                            "type": gtype.upper(),
                            "vmid": g.get("vmid"),
                            "name": str(g.get("name") or f"{gtype}-{g.get('vmid')}"),
                            "status": str(g.get("status") or ""),
                            "cpu_pct": round(float(g.get("cpu") or 0) * 100.0, 1),
                            "mem_mb": round(int(g.get("mem") or 0) / (1024 * 1024)),
                            "maxmem_mb": round(int(g.get("maxmem") or 0) / (1024 * 1024)),
                        })
                except Exception:
                    pass
            storages = []
            try:
                for sp in (_pve_get(f"/api2/json/nodes/{urllib.parse.quote(node)}/storage") or []):
                    tot_b = int(sp.get("total") or 0)
                    used_b = int(sp.get("used") or 0)
                    if tot_b <= 0:
                        continue
                    storages.append({
                        "storage": str(sp.get("storage") or ""),
                        "type": str(sp.get("type") or ""),
                        "used_gb": round(used_b / (1024**3), 1),
                        "total_gb": round(tot_b / (1024**3), 1),
                        "percent": round(used_b * 100.0 / tot_b, 1),
                    })
            except Exception:
                pass
            loadavg = st.get("loadavg")
            load1m = str(loadavg[0]) if isinstance(loadavg, list) and loadavg else ""
            guests.sort(key=lambda x: (0 if x["status"] == "running" else 1, x.get("vmid") or 0))
            nodes_out.append({
                "node": node,
                "online": True,
                "cpu_pct": cpu_pct,
                "mem_pct": mem_pct,
                "mem_used_gb": round(mem_used / (1024**3), 1),
                "mem_total_gb": round(mem_total / (1024**3), 1),
                "uptime_sec": int(st.get("uptime") or 0),
                "load1m": load1m,
                "storages": storages,
                "guests": guests,
            })
        except Exception as exc:
            nodes_out.append({"node": node, "online": False, "error": type(exc).__name__, "guests": []})
    return _cache_set("pve", {"ok": True, "nodes": nodes_out, "updated_at": int(time.time())})


def _ws_exchange(host: str, port: int, send_text: str | None = None, timeout: float = 1.8) -> str | None:
    """Minimal stdlib RFC 6455 WebSocket client for one-shot FramePad PC Agent reads/commands."""
    key = base64.b64encode(os.urandom(16)).decode("ascii")
    with socket.create_connection((host, port), timeout=timeout) as sock:
        sock.settimeout(timeout)
        req = (
            f"GET / HTTP/1.1\r\n"
            f"Host: {host}:{port}\r\n"
            f"Upgrade: websocket\r\n"
            f"Connection: Upgrade\r\n"
            f"Sec-WebSocket-Key: {key}\r\n"
            f"Sec-WebSocket-Version: 13\r\n\r\n"
        )
        sock.sendall(req.encode("ascii"))
        buf = b""
        while b"\r\n\r\n" not in buf:
            chunk = sock.recv(2048)
            if not chunk:
                return None
            buf += chunk
        hdr, rest = buf.split(b"\r\n\r\n", 1)
        if b"101" not in hdr.split(b"\r\n", 1)[0]:
            return None
        if send_text is not None:
            payload = send_text.encode("utf-8")
            mask = os.urandom(4)
            masked = bytes(b ^ mask[i % 4] for i, b in enumerate(payload))
            ln = len(payload)
            if ln < 126:
                frame = bytes([0x81, 0x80 | ln]) + mask + masked
            else:
                frame = bytes([0x81, 0x80 | 126]) + struct.pack("!H", ln) + mask + masked
            sock.sendall(frame)
            return "OK"
        # Read first text frame
        def _read_exact(n: int) -> bytes:
            nonlocal rest
            while len(rest) < n:
                chunk = sock.recv(4096)
                if not chunk:
                    raise EOFError("ws closed")
                rest += chunk
            out, rest = rest[:n], rest[n:]
            return out

        for _ in range(3):
            b1, b2 = _read_exact(2)
            opcode = b1 & 0x0F
            ln = b2 & 0x7F
            if ln == 126:
                ln = struct.unpack("!H", _read_exact(2))[0]
            elif ln == 127:
                ln = struct.unpack("!Q", _read_exact(8))[0]
            data = _read_exact(ln)
            if opcode == 1:
                return data.decode("utf-8", errors="replace")
    return None


def get_pc_status() -> dict:
    hit = _cache_get("pc", 4.0)
    if hit:
        return hit
    cfg = _load_merged_config()
    cands = cfg.get("_device_pc_candidates") or []
    if not cands:
        return {"ok": False, "online": False, "error": "pcHost not configured"}
    for host, port in cands[:3]:
        try:
            txt = _ws_exchange(host, int(port), send_text=None, timeout=1.6)
            if txt:
                m = json.loads(txt)
                if isinstance(m, dict):
                    return _cache_set("pc", {"ok": True, "online": True, "host": host, "port": int(port), "metrics": m, "updated_at": int(time.time())})
        except Exception:
            continue
    return _cache_set("pc", {"ok": True, "online": False, "hosts": [f"{h}:{p}" for h, p in cands[:3]], "updated_at": int(time.time())})


def send_pc_command(cmd: str, value=None) -> dict:
    cmd = str(cmd or "").strip()
    if cmd not in _ALLOWED_PC_CMDS:
        return {"ok": False, "error": f"command not allowed: {cmd}"}
    cfg = _load_merged_config()
    cands = cfg.get("_device_pc_candidates") or []
    payload = {"cmd": cmd}
    if value is not None:
        payload["value"] = value
    msg = json.dumps(payload)
    for host, port in cands[:3]:
        try:
            res = _ws_exchange(host, int(port), send_text=msg, timeout=2.0)
            if res == "OK":
                return {"ok": True, "host": host, "cmd": cmd}
        except Exception:
            continue
    return {"ok": False, "error": "Win PC Agent unreachable"}


def _load_events() -> list[dict]:
    with _EVENTS_LOCK:
        if not os.path.isfile(EVENTS_PATH):
            return []
        try:
            data = json.load(open(EVENTS_PATH, "r", encoding="utf-8"))
            return data if isinstance(data, list) else []
        except Exception:
            return []


def _save_events(events: list[dict]) -> None:
    os.makedirs(os.path.dirname(EVENTS_PATH), exist_ok=True)
    tmp = f"{EVENTS_PATH}.{os.getpid()}.tmp"
    with _EVENTS_LOCK:
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(events, f, ensure_ascii=False, indent=2)
            f.write("\n")
        os.replace(tmp, EVENTS_PATH)


def list_events() -> dict:
    ev = _load_events()
    ev.sort(key=lambda x: (str(x.get("date") or ""), str(x.get("time") or "")))
    return {"ok": True, "events": ev}


def save_event(body: dict) -> dict:
    title = str(body.get("title") or "").strip()[:80]
    date_s = str(body.get("date") or "").strip()
    if not title or not re.match(r"^\d{4}-\d{2}-\d{2}$", date_s):
        return {"ok": False, "error": "标题或日期格式无效 (YYYY-MM-DD)"}
    time_s = str(body.get("time") or "全天").strip()[:16] or "全天"
    repeat = str(body.get("repeat") or "none").lower()
    if repeat not in ("none", "weekly", "monthly", "yearly"):
        repeat = "none"
    eid = str(body.get("id") or "").strip() or uuid.uuid4().hex[:12]
    events = _load_events()
    rec = {"id": eid, "title": title, "date": date_s, "time": time_s, "repeat": repeat, "updated_at": int(time.time())}
    idx = next((i for i, e in enumerate(events) if e.get("id") == eid), None)
    if idx is not None:
        events[idx] = rec
    else:
        events.append(rec)
    _save_events(events)
    return {"ok": True, "event": rec, "events": events}


def get_nas_details() -> dict:
    hit = _cache_get("nas_det", 10.0)
    if hit:
        return hit
    try:
        from config.shared_config import ensure_config
        snmp_port = int((ensure_config().get("snmp") or {}).get("listen_port", 61208) or 61208)
    except Exception:
        snmp_port = 61208

    def _get(ep: str):
        req = urllib.request.Request(f"http://127.0.0.1:{snmp_port}{ep}", headers={"Accept": "application/json"})
        with urllib.request.urlopen(req, timeout=2.5) as r:
            return json.loads(r.read().decode("utf-8"))

    try:
        summary = _get("/api/4/summary") or {}
        fs_list = _get("/api/4/fs") or []
        sensors = _get("/api/4/sensors") or []
        nets_raw = []
        try:
            nets_raw = _get("/api/4/network") or []
        except Exception:
            nets_raw = []
        rx_bps = sum(float(n.get("bytes_recv_rate_per_sec") or 0) for n in (nets_raw if isinstance(nets_raw, list) else []) if isinstance(n, dict))
        tx_bps = sum(float(n.get("bytes_sent_rate_per_sec") or 0) for n in (nets_raw if isinstance(nets_raw, list) else []) if isinstance(n, dict))
        nodes = [
            {
                "name": str(n.get("name") or "NAS"),
                "online": bool(n.get("ok", False)),
                "cpu_pct": n.get("cpu"),
                "mem_pct": n.get("mem"),
            }
            for n in (summary.get("nodes") or [])[:8]
            if isinstance(n, dict)
        ]
        disks = [
            {
                "mnt": str(d.get("mnt_point") or ""),
                "size_gb": round(float(d.get("size") or 0) / (1024**3), 1),
                "used_gb": round(float(d.get("used") or 0) / (1024**3), 1),
                "percent": round(float(d.get("percent") or 0), 1),
            }
            for d in (fs_list if isinstance(fs_list, list) else [])[:24]
            if isinstance(d, dict)
        ]
        temps = [
            {
                "label": str(t.get("label") or ""),
                "value": round(float(t.get("value") or 0), 1),
            }
            for t in (sensors if isinstance(sensors, list) else [])[:24]
            if isinstance(t, dict) and t.get("value") is not None
        ]
        return _cache_set("nas_det", {
            "ok": True,
            "nodes": nodes,
            "disks": disks,
            "sensors": temps,
            "rx_mbps": round(rx_bps * 8 / 1e6, 2),
            "tx_mbps": round(tx_bps * 8 / 1e6, 2),
            "updated_at": int(time.time()),
        })
    except Exception as exc:
        return {"ok": False, "error": str(exc), "nodes": [], "disks": [], "sensors": []}


def haos_assist(text: str) -> dict:
    msg = str(text or "").strip()[:200]
    if not msg:
        return {"ok": False, "error": "指令不能为空"}
    cfg = _load_merged_config()
    try:
        res = _haos_req(cfg, "/api/conversation/process", method="POST", payload={"text": msg, "language": "zh-CN"}, timeout=10.0)
        speech = ((((res or {}).get("response") or {}).get("speech") or {}).get("plain") or {}).get("speech") or ""
        return {"ok": True, "reply": str(speech)}
    except Exception as exc:
        return {"ok": False, "error": str(exc)}


def haos_speak(entity_id: str, text: str) -> dict:
    msg = str(text or "").strip()[:200]
    if not msg or not _ENTITY_RE.match(str(entity_id or "")):
        return {"ok": False, "error": "参数无效"}
    return call_haos_service("text", "set_value", entity_id, {"value": msg})


def get_haos_logbook(hours: int = 12) -> dict:
    hours = max(1, min(48, int(hours or 12)))
    cfg = _load_merged_config()
    try:
        now = datetime.datetime.now(datetime.timezone.utc)
        start = now - datetime.timedelta(hours=hours)
        qs = urllib.parse.urlencode({"end_time": now.strftime("%Y-%m-%dT%H:%M:%SZ")})
        raw = _haos_req(cfg, f"/api/logbook/{start.strftime('%Y-%m-%dT%H:%M:%SZ')}?{qs}", timeout=8.0)
        out = []
        if isinstance(raw, list):
            for it in reversed(raw):
                if not isinstance(it, dict):
                    continue
                nm = str(it.get("name") or "")
                eid = str(it.get("entity_id") or "")
                msg = str(it.get("message") or it.get("state") or "")
                if any(k in eid.lower() for k in ("_time", "_date", "heartbeat", "uptime", "signal")):
                    continue
                out.append({"when": str(it.get("when") or ""), "name": nm or eid, "entity_id": eid, "message": msg})
                if len(out) >= 40:
                    break
        return {"ok": True, "hours": hours, "entries": out}
    except Exception as exc:
        return {"ok": False, "error": str(exc), "entries": []}


def get_camera_snapshot(entity_id: str) -> tuple[bytes, str] | None:
    if not _ENTITY_RE.match(str(entity_id or "")) or not str(entity_id).startswith("camera."):
        return None
    cfg = _load_merged_config()
    base = str(cfg.get("haosBaseUrl") or "").strip().rstrip("/")
    tok = str(cfg.get("haosToken") or "").strip()
    if not (base and tok):
        return None
    try:
        req = urllib.request.Request(f"{base}/api/camera_proxy/{urllib.parse.quote(entity_id)}", headers={"Authorization": f"Bearer {tok}"})
        with urllib.request.urlopen(req, timeout=5.0) as r:
            return r.read(), r.headers.get("Content-Type") or "image/jpeg"
    except Exception:
        return None


def send_pc_wol() -> dict:
    cfg = _load_merged_config()
    mac_raw = str(cfg.get("pcMacAddress") or "").strip()
    hex_str = re.sub(r"[^0-9a-fA-F]", "", mac_raw)
    if len(hex_str) != 12:
        return {"ok": False, "error": "服务端未配置有效的 pcMacAddress"}
    pkt = b"\xff" * 6 + bytes.fromhex(hex_str) * 16
    targets = ["255.255.255.255"]
    pc_host = str(cfg.get("pcHost") or "").strip()
    m_ip = re.match(r"^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.\d{1,3}$", pc_host)
    if m_ip:
        bcast = f"{m_ip.group(1)}.{m_ip.group(2)}.{m_ip.group(3)}.255"
        if bcast not in targets:
            targets.append(bcast)
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
            s.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
            for tgt in targets:
                try:
                    s.sendto(pkt, (tgt, 9))
                except OSError:
                    pass
        return {"ok": True, "mac": mac_raw, "targets": targets}
    except Exception as exc:
        return {"ok": False, "error": str(exc)}


def get_family_notes() -> dict:
    p = _devices_path()
    if not p or not os.path.isfile(p):
        return {"ok": True, "notes": []}
    try:
        d = json.load(open(p, "r", encoding="utf-8")) or {}
        now = time.time()
        notes = [n for n in (d.get("family_notes") or []) if isinstance(n, dict) and (not n.get("expires_at") or float(n.get("expires_at")) > now)]
        return {"ok": True, "notes": notes[:10]}
    except Exception:
        return {"ok": True, "notes": []}


def get_client_profile(client_id: str = "default") -> dict:
    """Return Android-aligned non-secret FramePadConfig fields from devices.json."""
    cfg = _load_merged_config()
    p = _devices_path()
    dev_ov = {}
    if p and os.path.isfile(p):
        try:
            raw = json.load(open(p, "r", encoding="utf-8")) or {}
            devs = raw.get("devices") or {}
            # Exact match or first richer profile fallback
            if client_id in devs and isinstance(devs[client_id], dict):
                dev_ov = devs[client_id].get("overrides") or {}
            elif devs:
                first_dev = next((d for d in devs.values() if isinstance(d, dict) and d.get("overrides")), None)
                if first_dev:
                    dev_ov = first_dev.get("overrides") or {}
        except Exception:
            pass
    merged = {**cfg, **dev_ov}
    pinned_ids_raw = str(merged.get("haosEntityIds") or "")
    pinned_ids = [x.strip() for x in pinned_ids_raw.split(",") if x.strip() and _ENTITY_RE.match(x.strip())][:12]
    safe = {
        "layoutMode": str(merged.get("layoutMode") or "STACKED"),
        "stackedFramePosition": str(merged.get("stackedFramePosition") or "LEFT"),
        "frameSplitRatio": float(merged.get("frameSplitRatio") or 0.57),
        "floatingBgAlpha": float(merged.get("floatingBgAlpha") or 0.48),
        "floatingCardScale": float(merged.get("floatingCardScale") or 1.0),
        "floatingShowPhotoMeta": bool(merged.get("floatingShowPhotoMeta", True)),
        "uiScale": float(merged.get("uiScale") or 1.0),
        "calendarDefaultView": str(merged.get("calendarDefaultView") or "WEEK"),
        "showCalendarCard": bool(merged.get("showCalendarCard", True)),
        "showPcCard": bool(merged.get("showPcCard", True)),
        "showPveCard": bool(merged.get("showPveCard", True)),
        "showOmvCard": bool(merged.get("showOmvCard", True)),
        "showSparklines": bool(merged.get("showSparklines", True)),
        "stackedPinnedCount": int(merged.get("stackedPinnedCount") or 4),
        "photoIntervalSec": int(merged.get("photoIntervalSec") or 15),
        "photoScaleMode": str(merged.get("photoScaleMode") or "FIT"),
        "photoSortOrder": str(merged.get("photoSortOrder") or "SHUFFLE"),
        "photoTransitionStyle": str(merged.get("photoTransitionStyle") or "CROSSFADE"),
        "photoFrameStyle": str(merged.get("photoFrameStyle") or "AMBIENT_BLUR"),
        "photoIncludeVideos": bool(merged.get("photoIncludeVideos", True)),
        "photoVideoMuted": bool(merged.get("photoVideoMuted", False)),
        "photoAutoCollage": bool(merged.get("photoAutoCollage", True)),
        "photoPlayMotion": bool(merged.get("photoPlayMotion", True)),
        "photoFilterNonScenic": bool(merged.get("photoFilterNonScenic", True)),
        "photoCollapseBursts": bool(merged.get("photoCollapseBursts", True)),
        "photoBgmEnabled": bool(merged.get("photoBgmEnabled", False)),
        "photoBgmVolumePct": int(merged.get("photoBgmVolumePct") or 35),
        "photoOnThisDayWindowDays": int(merged.get("photoOnThisDayWindowDays") or 3),
        "dayStartHour": int(merged.get("dayStartHour") or 7),
        "dayBrightnessPct": int(merged.get("dayBrightnessPct") or 70),
        "eveningStartHour": int(merged.get("eveningStartHour") or 19),
        "eveningBrightnessPct": int(merged.get("eveningBrightnessPct") or 25),
        "nightStartHour": int(merged.get("nightStartHour") or 23),
        "nightBrightnessPct": int(merged.get("nightBrightnessPct") or 5),
        "autoNightClockMode": bool(merged.get("autoNightClockMode", True)),
        "guestLockEnabled": bool(merged.get("guestLockEnabled", False)),
        "cpuAlertThresholdPct": int(merged.get("cpuAlertThresholdPct") or 85),
        "tempAlertThresholdC": int(merged.get("tempAlertThresholdC") or 75),
        "diskAlertThresholdPct": int(merged.get("diskAlertThresholdPct") or 85),
        "pinnedEntityIds": pinned_ids,
    }
    return {"ok": True, "client": client_id, "profile": safe}


def delete_event(event_id: str) -> dict:
    eid = str(event_id or "").strip()
    events = [e for e in _load_events() if e.get("id") != eid]
    _save_events(events)
    return {"ok": True, "events": events}
