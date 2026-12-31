#!/usr/bin/env python3
import argparse
import base64
import colorsys
import concurrent.futures
from contextlib import closing
import datetime
import hashlib
import json
import math
import mimetypes
import os
import random
import re
import socket
import sqlite3
import struct
import sys
import threading
import time
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, quote, unquote, urlparse

from PIL import Image, ImageOps

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if BASE_DIR not in sys.path:
    sys.path.insert(0, BASE_DIR)

from config.shared_config import CACHE_DIR, STATIC_DIR, ensure_config, get_config_mtime

DISPLAY_HTML_PATH = os.path.join(STATIC_DIR, "display.html")
if not os.path.isfile(DISPLAY_HTML_PATH):
    DISPLAY_HTML_PATH = os.path.join(BASE_DIR, "static", "display.html")
LITE_HTML_PATH = os.path.join(STATIC_DIR, "lite.html")
if not os.path.isfile(LITE_HTML_PATH):
    LITE_HTML_PATH = os.path.join(BASE_DIR, "static", "lite.html")
DISPLAY_ADMIN_HTML_PATH = os.path.join(STATIC_DIR, "display_admin.html")
if not os.path.isfile(DISPLAY_ADMIN_HTML_PATH):
    DISPLAY_ADMIN_HTML_PATH = os.path.join(BASE_DIR, "static", "display_admin.html")
DISPLAY_MODALS_JS_PATH = os.path.join(STATIC_DIR, "display_modals.js")
if not os.path.isfile(DISPLAY_MODALS_JS_PATH):
    DISPLAY_MODALS_JS_PATH = os.path.join(BASE_DIR, "static", "display_modals.js")
DISPLAY_EXTRAS_JS_PATH = os.path.join(STATIC_DIR, "display_extras.js")
if not os.path.isfile(DISPLAY_EXTRAS_JS_PATH):
    DISPLAY_EXTRAS_JS_PATH = os.path.join(BASE_DIR, "static", "display_extras.js")

DISPLAY_CLIENTS_PATH = os.path.join(CACHE_DIR, "display_clients.json")
_DISPLAY_CLIENTS_LOCK = threading.Lock()

try:
    from services import display_hub as _display_hub
except Exception:
    try:
        import display_hub as _display_hub
    except Exception:
        _display_hub = None


def _parse_wh(val: str) -> tuple[int, int] | None:
    m = re.match(r"^\s*(\d{3,4})\s*[xX×]\s*(\d{3,4})\s*$", str(val or ""))
    if not m:
        return None
    w, h = int(m.group(1)), int(m.group(2))
    return (w, h) if (w >= 320 and h >= 200) else None


def _ratio_label(w: int, h: int) -> str:
    if not (w and h):
        return ""
    r = w / float(h)
    for label, target in (("16:10", 1.6), ("16:9", 16.0 / 9.0), ("3:2", 1.5), ("4:3", 4.0 / 3.0), ("5:4", 1.25), ("21:9", 21.0 / 9.0)):
        if abs(r - target) < 0.035:
            return label
    return f"{r:.2f}:1"


def _compute_correction(sig_w: int, sig_h: int, panel_w: int, panel_h: int, enabled: bool = True) -> dict:
    if not (sig_w and sig_h and panel_w and panel_h):
        return {"needed": False, "scale_x": 1.0, "scale_y": 1.0, "sig_ratio": "", "panel_ratio": "", "note": "缺少尺寸信息"}
    r_sig = sig_w / float(sig_h)
    r_pan = panel_w / float(panel_h)
    needed = abs(r_sig - r_pan) > 0.025
    sx, sy = 1.0, 1.0
    note = "比例一致，无需软件校正"
    if needed and enabled:
        if r_sig > r_pan:
            # e.g. 16:9 signal stretched vertically on 16:10 panel -> pre-compress Y by r_pan / r_sig
            sy = round(r_pan / r_sig, 4)
            note = f"信号 {_ratio_label(sig_w, sig_h)} → 面板 {_ratio_label(panel_w, panel_h)}，纵向预补偿 scaleY({sy})"
        else:
            sx = round(r_sig / r_pan, 4)
            note = f"信号 {_ratio_label(sig_w, sig_h)} → 面板 {_ratio_label(panel_w, panel_h)}，横向预补偿 scaleX({sx})"
    elif needed and not enabled:
        note = f"比例不一致（{_ratio_label(sig_w, sig_h)} vs {_ratio_label(panel_w, panel_h)}），软件校正已关闭"
    return {
        "needed": needed,
        "scale_x": sx,
        "scale_y": sy,
        "sig_ratio": _ratio_label(sig_w, sig_h),
        "panel_ratio": _ratio_label(panel_w, panel_h),
        "note": note,
    }


def _load_display_clients() -> dict:
    with _DISPLAY_CLIENTS_LOCK:
        if not os.path.isfile(DISPLAY_CLIENTS_PATH):
            return {}
        try:
            with open(DISPLAY_CLIENTS_PATH, "r", encoding="utf-8") as f:
                data = json.load(f)
            return data if isinstance(data, dict) else {}
        except Exception:
            return {}


def _save_display_clients(store: dict) -> None:
    os.makedirs(os.path.dirname(DISPLAY_CLIENTS_PATH), exist_ok=True)
    tmp = f"{DISPLAY_CLIENTS_PATH}.{os.getpid()}.tmp"
    with _DISPLAY_CLIENTS_LOCK:
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(store, f, ensure_ascii=False, indent=2)
            f.write("\n")
        os.replace(tmp, DISPLAY_CLIENTS_PATH)


def _recommend_modes(reported: dict) -> list[dict]:
    edid_wh = _parse_wh(reported.get("edid_native") or "") or _parse_wh(reported.get("current_mode") or "") or (1920, 1080)
    pw, ph = edid_wh
    r_pan = pw / float(ph)
    soc = str(reported.get("soc") or "").lower()
    is_meson_s805 = ("s805" in soc) or ("meson8b" in soc) or ("onecloud" in soc) or ("armv7" in str(reported.get("arch") or "").lower() and "meson" in str(reported.get("kernel") or "").lower())

    modes = reported.get("modes") or []
    seen = set()
    candidates: list[dict] = []
    for m in modes:
        res_str = str(m.get("mode") if isinstance(m, dict) else m).strip()
        wh = _parse_wh(res_str)
        if not wh or res_str in seen:
            continue
        seen.add(res_str)
        w, h = wh
        r = w / float(h)
        rates = m.get("rates") if isinstance(m, dict) else []
        rate = 60
        if isinstance(rates, list) and rates:
            rate = 60 if any(abs(float(x) - 60) < 1.5 for x in rates) else round(float(rates[0]))
        corr = _compute_correction(w, h, pw, ph, enabled=True)
        exact_ratio = not corr["needed"]
        is_cea_1080 = (w, h) == (1920, 1080)
        is_cea_720 = (w, h) == (1280, 720)
        is_native = (w, h) == (pw, ph)

        score = 0
        tag = "备选"
        notes = []
        if is_native and not is_meson_s805:
            score += 100
            tag = "原生最佳"
            notes.append("显示器点对点原生分辨率")
        elif is_cea_720 and is_meson_s805:
            score += 95
            tag = "推荐 · 最稳低频"
            notes.append("精确 74.25MHz CEA 锁频，抗线材衰减、无绿斑")
        elif is_cea_1080 and is_meson_s805:
            score += 90
            tag = "推荐 · 高清优先"
            notes.append("精确 148.5MHz CEA 锁频（需短/高质量 HDMI 线）")
        elif is_cea_1080:
            score += 88
            tag = "高清通用"
            notes.append("标准 1080p60 CEA 模式")
        elif is_cea_720:
            score += 75
            tag = "低带宽稳定"
            notes.append("标准 720p60 CEA 模式")
        elif exact_ratio and w >= 1280:
            score += 55 if not is_meson_s805 else 42
            tag = "等比试验" if is_meson_s805 else "原生比例"
            notes.append("与面板同比例，无需软件纠偏")
            if is_meson_s805:
                notes.append("注意：S805 非标时钟可能出现 PLL 偏差/重影")
        else:
            score += 15 if w >= 1024 else 5

        if exact_ratio:
            score += 8
        if corr["needed"]:
            notes.append(f"建议开启比例纠偏 ({corr['note']})")

        if score < 30 and not is_native:
            continue
        candidates.append({
            "resolution": f"{w}x{h}",
            "rate": rate,
            "ratio": _ratio_label(w, h),
            "exact_ratio": exact_ratio,
            "needs_correction": corr["needed"],
            "scale_x": corr["scale_x"],
            "scale_y": corr["scale_y"],
            "pll_safe": (is_cea_720 or is_cea_1080) if is_meson_s805 else True,
            "tag": tag,
            "note": "；".join(notes),
            "score": score,
        })

    candidates.sort(key=lambda x: (-x["score"], -int(x["resolution"].split("x")[0])))
    return candidates[:6]


def _build_client_view(client_id: str, entry: dict) -> dict:
    reported = entry.get("reported") or {}
    desired = entry.get("desired") or {}
    recs = _recommend_modes(reported) if reported else []
    default_res = (recs[0]["resolution"] if recs else str(reported.get("current_mode") or "1280x720"))
    res = str(desired.get("resolution") or default_res)
    rate = int(desired.get("rate") or 60)
    mode = "full" if str(desired.get("mode") or "lite") == "full" else "lite"
    auto_correct = bool(desired.get("auto_correct", True))
    use_gpu = bool(desired.get("use_gpu", True))
    fit = "cover" if str(desired.get("fit") or "contain") == "cover" else "contain"
    interval = max(4, min(3600, int(desired.get("interval") or 18)))
    dual = bool(desired.get("dual", True))
    night = str(desired.get("night") if desired.get("night") is not None else "00:00-07:00").strip()
    panel_str = str(desired.get("panel_override") or reported.get("edid_native") or "")
    sig_wh = _parse_wh(res) or (1280, 720)
    pan_wh = _parse_wh(panel_str) or sig_wh
    corr = _compute_correction(sig_wh[0], sig_wh[1], pan_wh[0], pan_wh[1], enabled=auto_correct)
    url_prefix = "/display/" if mode == "full" else "/lite/"
    qs_parts = [
        f"client={quote(client_id, safe='')}",
        f"interval={interval}",
        f"fit={fit}",
        f"dual={'1' if dual else '0'}",
        f"sig={sig_wh[0]}x{sig_wh[1]}",
        f"panel={pan_wh[0]}x{pan_wh[1]}",
        f"correct={'1' if auto_correct else '0'}",
    ]
    if night:
        qs_parts.append(f"night={quote(night, safe=':-')}")
    if mode == "full":
        qs_parts.append("lite=0&video=1")
    scene_preset = str(desired.get("scene_preset") or "").strip()
    if scene_preset:
        qs_parts.append(f"scene={quote(scene_preset, safe='')}")
    room = str(desired.get("room") or "").strip()
    screen_schedule = str(desired.get("screen_schedule") or "").strip()
    return {
        "client": client_id,
        "updated_at": entry.get("updated_at", 0),
        "reported": reported,
        "desired": {
            "resolution": res,
            "rate": rate,
            "mode": mode,
            "auto_correct": auto_correct,
            "use_gpu": use_gpu,
            "fit": fit,
            "interval": interval,
            "dual": dual,
            "night": night,
            "panel_override": str(desired.get("panel_override") or ""),
            "scene_preset": scene_preset,
            "room": room,
            "screen_schedule": screen_schedule,
            "version": int(desired.get("version") or 1),
        },
        "screenshot_at": int(entry.get("screenshot_at") or 0),
        "pending_commands": list(entry.get("pending_commands") or []),
        "correction": corr,
        "recommended_url_path": f"{url_prefix}?{'&'.join(qs_parts)}",
        "recommendations": recs,
    }

_WEATHER_CACHE_LOCK = threading.Lock()
_WEATHER_CACHE: dict = {"at": 0.0, "payload": None}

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


def _fetch_haos_state(base: str, token: str, entity_id: str, timeout: float = 3.0) -> dict | None:
    if not (base and token and entity_id):
        return None
    url = f"{base.rstrip('/')}/api/states/{quote(entity_id, safe='._-')}"
    req = urllib.request.Request(url, headers={"Authorization": f"Bearer {token}", "Accept": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def _get_display_weather(force: bool = False) -> dict:
    now = time.time()
    with _WEATHER_CACHE_LOCK:
        cached = _WEATHER_CACHE.get("payload")
        if not force and cached and (now - _WEATHER_CACHE.get("at", 0.0)) < 120.0:
            return cached

    cfg_dir = os.path.dirname(os.path.join(os.path.dirname(CACHE_DIR), "config")) if CACHE_DIR else BASE_DIR
    candidates = [
        os.environ.get("FRAMEPAD_DEVICES_PATH") or "",
        os.path.join(os.path.dirname(os.path.dirname(CACHE_DIR)), "config", "devices.json"),
        os.path.join(BASE_DIR, "config", "devices.json"),
    ]
    dev_path = next((p for p in candidates if p and os.path.isfile(p)), "")
    if not dev_path:
        return {"ok": False, "error": "weather not configured"}

    try:
        with open(dev_path, "r", encoding="utf-8") as f:
            dev_data = json.load(f) or {}
        cc = dev_data.get("common_config") or {}
        base = str(cc.get("haosBaseUrl") or cc.get("haosUrl") or "").strip().rstrip("/")
        token = str(cc.get("haosToken") or "").strip()
        ent = str(cc.get("haosWeatherEntityId") or "").strip()
        if not (base and token and ent):
            return {"ok": False, "error": "haos weather entity missing"}

        st = _fetch_haos_state(base, token, ent, timeout=3.5)
        if not isinstance(st, dict):
            raise RuntimeError("empty haos weather response")
        attrs = st.get("attributes") or {}
        raw_state = str(st.get("state") or "").strip()
        cond_desc = str(attrs.get("condition_desc") or "").strip() or _CONDITION_ZH.get(raw_state, raw_state)
        fname = str(attrs.get("friendly_name") or "").strip()
        city = fname.replace("天气", "").strip().split()[0] if fname else ent.split(".")[-1]

        outdoor_temp = None
        out_ent = str(cc.get("haosOutdoorTempEntityId") or "").strip()
        if out_ent:
            try:
                ost = _fetch_haos_state(base, token, out_ent, timeout=2.0)
                if isinstance(ost, dict):
                    outdoor_temp = float(ost.get("state"))
            except Exception:
                outdoor_temp = None

        forecast_out = []
        raw_fc = attrs.get("forecast")
        today_dt = datetime.date.today()
        today_str = today_dt.isoformat()
        prev_dt = None
        if isinstance(raw_fc, list):
            for fitem in raw_fc:
                if not isinstance(fitem, dict):
                    continue
                dt_raw = str(fitem.get("datetime") or "")[:10]
                if dt_raw:
                    try:
                        cur_d = datetime.date.fromisoformat(dt_raw)
                        # Handle Caiyun/HAOS year-rollover bug (e.g. 2026-12-31 -> 2026-01-01)
                        if prev_dt and cur_d < prev_dt and cur_d.month <= 2 and prev_dt.month >= 11:
                            cur_d = cur_d.replace(year=prev_dt.year + 1)
                        elif cur_d < today_dt and cur_d.month == 1 and today_dt.month == 12:
                            cur_d = cur_d.replace(year=today_dt.year + 1)
                        prev_dt = cur_d
                        dt_raw = cur_d.isoformat()
                    except ValueError:
                        pass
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
                })
                if len(forecast_out) >= 7:
                    break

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
            "aqi": attrs.get("aqi"),
            "keypoint": str(attrs.get("forecast_keypoint") or "").strip(),
            "outdoor_temp": outdoor_temp,
            "forecast": forecast_out,
            "updated_at": int(now),
        }
        with _WEATHER_CACHE_LOCK:
            _WEATHER_CACHE["at"] = now
            _WEATHER_CACHE["payload"] = payload
        return payload
    except Exception as exc:
        with _WEATHER_CACHE_LOCK:
            stale = _WEATHER_CACHE.get("payload")
        if stale:
            return {**stale, "stale": True}
        return {"ok": False, "error": type(exc).__name__}

CATALOG_PATH = os.path.join(CACHE_DIR, "catalog.txt")
VIDEO_CATALOG_PATH = os.path.join(CACHE_DIR, "video_catalog.txt")
META_PATH = os.path.join(CACHE_DIR, "meta.json")
THUMB_DIR = os.path.join(CACHE_DIR, "thumbs")
GEO_DB_PATH = os.path.join(CACHE_DIR, "geo_cache.db")

_KEY_LOCKS_GUARD = threading.Lock()
_KEY_LOCKS: dict[str, threading.Lock] = {}
_EVICT_LOCK = threading.Lock()
_GEO_LOCK = threading.Lock()
_DECK_LOCK = threading.Lock()
_DECK_CACHE: dict[str, tuple[int, int, int]] = {}
_LAST_EVICT_AT = 0.0
_WARM_EXECUTOR = concurrent.futures.ThreadPoolExecutor(max_workers=2)


def _geo_db() -> sqlite3.Connection:
    os.makedirs(os.path.dirname(GEO_DB_PATH), exist_ok=True)
    conn = sqlite3.connect(GEO_DB_PATH, timeout=10)
    if not getattr(_geo_db, "_schema_ready", False):
        conn.execute("PRAGMA journal_mode=WAL")
        conn.execute(
            "CREATE TABLE IF NOT EXISTS geo_cache (grid_key TEXT PRIMARY KEY, location_name TEXT, updated_at REAL)"
        )
        conn.execute(
            "CREATE TABLE IF NOT EXISTS file_meta_cache (file_key TEXT PRIMARY KEY, meta_json TEXT, updated_at REAL, rel_path TEXT DEFAULT '', location_name TEXT DEFAULT '')"
        )
        conn.execute(
            "CREATE TABLE IF NOT EXISTS bad_media (rel_path TEXT PRIMARY KEY, reason TEXT, updated_at REAL)"
        )
        conn.execute(
            "CREATE TABLE IF NOT EXISTS deck_state (deck_key TEXT PRIMARY KEY, seed INTEGER, cursor INTEGER, total INTEGER, updated_at REAL)"
        )
        conn.execute(
            "CREATE TABLE IF NOT EXISTS shared_photo_state (rel_key TEXT PRIMARY KEY, is_favorite INTEGER DEFAULT 0, is_hidden INTEGER DEFAULT 0, allow_scenic INTEGER DEFAULT 0, caption TEXT DEFAULT '', updated_by TEXT DEFAULT '', updated_at REAL)"
        )
        conn.execute(
            "CREATE TABLE IF NOT EXISTS pinned_frame (target_client TEXT PRIMARY KEY, media_rel TEXT, media_url TEXT, caption TEXT, sender TEXT, expires_at REAL)"
        )
        for col in (
            "rel_path TEXT DEFAULT ''",
            "location_name TEXT DEFAULT ''",
            "width INTEGER DEFAULT 0",
            "height INTEGER DEFAULT 0",
            "is_portrait INTEGER DEFAULT 0",
            "focus_x REAL DEFAULT 0.5",
            "focus_y REAL DEFAULT 0.42",
            "dhash TEXT DEFAULT ''",
            "non_scenic INTEGER DEFAULT 0",
            "non_scenic_reason TEXT DEFAULT ''",
            "ym TEXT DEFAULT ''",
            "mmdd TEXT DEFAULT ''",
        ):
            try:
                conn.execute(f"ALTER TABLE file_meta_cache ADD COLUMN {col}")
            except sqlite3.OperationalError:
                pass
        _geo_db._schema_ready = True
    return conn


def _dms_to_deg(dms, ref: str | None) -> float | None:
    try:
        vals = []
        for x in dms:
            if hasattr(x, "numerator") and hasattr(x, "denominator"):
                vals.append(float(x.numerator) / float(x.denominator or 1))
            elif isinstance(x, (tuple, list)) and len(x) == 2:
                vals.append(float(x[0]) / float(x[1] or 1))
            else:
                vals.append(float(x))
        if len(vals) != 3:
            return None
        deg = vals[0] + vals[1] / 60.0 + vals[2] / 3600.0
        if ref and str(ref).upper().startswith(("S", "W")):
            deg = -deg
        return deg
    except Exception:
        return None


def _parse_filename_time(name: str) -> str:
    # IMG_20221001_103442 or MVIMG_20231203_090551 or VID_20210726_131730
    m = re.search(r"(19\d{2}|20\d{2})[-_]?(0[1-9]|1[0-2])[-_]?(0[1-9]|[12]\d|3[01])[_-]([01]\d|2[0-3])([0-5]\d)(\d{2})?", name)
    if m:
        return f"{m.group(1)}-{m.group(2)}-{m.group(3)} {m.group(4)}:{m.group(5)}"
    # mmexport1688274497710.jpg -> epoch ms
    m_ms = re.search(r"(?:mmexport|wx_camera_)(\d{13})", name)
    if m_ms:
        try:
            dt = datetime.datetime.fromtimestamp(int(m_ms.group(1)) / 1000.0)
            if 2005 <= dt.year <= 2035:
                return dt.strftime("%Y-%m-%d %H:%M")
        except Exception:
            pass
    # P40927-114827.jpg -> 2014-09-27 11:48
    m_p = re.match(r"P(\d)(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])-([01]\d|2[0-3])([0-5]\d)", name)
    if m_p:
        return f"201{m_p.group(1)}-{m_p.group(2)}-{m_p.group(3)} {m_p.group(4)}:{m_p.group(5)}"
    return ""


def _parse_mp4_meta(file_path: str) -> tuple[str, float | None, float | None]:
    captured = ""
    lat = None
    lon = None
    try:
        sz = os.path.getsize(file_path)
        with open(file_path, "rb") as f:
            pos = 0
            while pos + 8 <= sz:
                f.seek(pos)
                hdr = f.read(8)
                if len(hdr) < 8:
                    break
                atom_size, atom_type = struct.unpack(">I4s", hdr)
                if atom_size == 1:
                    ext = f.read(8)
                    if len(ext) < 8:
                        break
                    atom_size = struct.unpack(">Q", ext)[0]
                if atom_size < 8:
                    break
                if atom_type == b"moov":
                    moov_bytes = f.read(min(atom_size - 8, 2 * 1024 * 1024))
                    mvhd_idx = moov_bytes.find(b"mvhd")
                    if mvhd_idx >= 4 and mvhd_idx + 20 < len(moov_bytes):
                        ver = moov_bytes[mvhd_idx + 4]
                        if ver == 0:
                            ctime = struct.unpack(">I", moov_bytes[mvhd_idx + 8:mvhd_idx + 12])[0]
                        elif ver == 1 and mvhd_idx + 28 < len(moov_bytes):
                            ctime = struct.unpack(">Q", moov_bytes[mvhd_idx + 8:mvhd_idx + 16])[0]
                        else:
                            ctime = 0
                        if ctime > 2082844800:
                            unix_ts = ctime - 2082844800
                            dt = datetime.datetime.fromtimestamp(unix_ts)
                            if 2005 <= dt.year <= 2035:
                                captured = dt.strftime("%Y-%m-%d %H:%M")
                    # ISO6709 GPS string in QuickTime/Android metadata: e.g. +32.1826+119.5061/
                    m_xyz = re.search(rb"([+-]\d{1,2}\.\d{3,})([+-]\d{1,3}\.\d{3,})", moov_bytes)
                    if m_xyz:
                        lat_v = float(m_xyz.group(1).decode("ascii"))
                        lon_v = float(m_xyz.group(2).decode("ascii"))
                        if -90.0 <= lat_v <= 90.0 and -180.0 <= lon_v <= 180.0:
                            lat, lon = lat_v, lon_v
                    break
                pos += atom_size
    except Exception:
        pass
    return captured, lat, lon


def _reverse_geocode(lat: float, lon: float) -> str:
    grid_key = f"{round(lat / 0.003) * 0.003:.3f},{round(lon / 0.003) * 0.003:.3f}"
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                row = conn.execute("SELECT location_name FROM geo_cache WHERE grid_key = ?", (grid_key,)).fetchone()
                if row and row[0]:
                    return str(row[0])
        except Exception:
            pass

    location_name = ""
    try:
        url = f"https://api.bigdatacloud.net/data/reverse-geocode-client?latitude={lat:.5f}&longitude={lon:.5f}&localityLanguage=zh-hans"
        req = urllib.request.Request(url, headers={"User-Agent": "FramePad/0.3"})
        with urllib.request.urlopen(req, timeout=2.5) as resp:
            d = json.loads(resp.read().decode("utf-8"))
        sub = str(d.get("principalSubdivision") or "").strip()
        city = str(d.get("city") or "").strip()
        loc = str(d.get("locality") or "").strip()
        parts = []
        for p in (sub, city, loc):
            if p and p not in parts and p != "中华人民共和国":
                parts.append(p)
        # Drop redundant province when city == municipality (e.g. 上海市) or keep concise 2-part city + district
        if len(parts) >= 3 and parts[0].endswith(("省", "自治区")):
            location_name = f"{parts[1]} · {parts[2]}"
        elif len(parts) >= 2:
            location_name = f"{parts[0]} · {parts[1]}"
        elif parts:
            location_name = parts[0]
    except Exception:
        pass

    if not location_name:
        ns = "N" if lat >= 0 else "S"
        ew = "E" if lon >= 0 else "W"
        location_name = f"{abs(lat):.2f}°{ns}, {abs(lon):.2f}°{ew}"
        with _GEO_LOCK:
            try:
                with closing(_geo_db()) as conn:
                    conn.execute(
                        "INSERT OR IGNORE INTO geo_cache(grid_key, location_name, updated_at) VALUES (?, ?, ?)",
                        (grid_key, location_name, time.time()),
                    )
                    conn.commit()
            except Exception:
                pass
    else:
        with _GEO_LOCK:
            try:
                with closing(_geo_db()) as conn:
                    conn.execute(
                        "INSERT OR REPLACE INTO geo_cache(grid_key, location_name, updated_at) VALUES (?, ?, ?)",
                        (grid_key, location_name, time.time()),
                    )
                    conn.commit()
            except Exception:
                pass
    return location_name


def resolve_any_media_file(rel_or_url: str, pcfg: dict) -> tuple[str | None, bool]:
    raw = rel_or_url.strip()
    if raw.startswith(("http://", "https://")):
        raw = urlparse(raw).path
    raw = raw.lstrip("/")
    web_prefix = str(pcfg.get("web_prefix", "/framepad-photos")).strip("/")
    if web_prefix and raw.startswith(web_prefix + "/"):
        raw = raw[len(web_prefix) + 1:]
    if raw.startswith("thumb/"):
        raw = raw[len("thumb/"):]

    parts = raw.split("/", 1)
    if len(parts) != 2:
        return None, False
    seg, sub_encoded = parts
    is_video = seg.startswith("video")
    cfg_key = "video_roots" if is_video else "roots"
    default_roots = ["/media/video"] if is_video else ["/media/photo"]
    roots = [str(r).rstrip("/") for r in pcfg.get(cfg_key, default_roots) if str(r).strip()]
    base_name = "video" if is_video else "media"
    if seg == base_name:
        idx = 0
    elif seg.startswith(base_name + "-") and seg[len(base_name) + 1:].isdigit():
        idx = int(seg[len(base_name) + 1:])
    else:
        return None, is_video
    if idx < 0 or idx >= len(roots):
        return None, is_video
    root_real = os.path.realpath(roots[idx])
    sub_rel = unquote(sub_encoded).lstrip("/")
    skip_dirs = {str(x) for x in pcfg.get("skip_dirs", [])}
    rel_parts = [p for p in sub_rel.replace("\\", "/").split("/") if p]
    if any(p.startswith(".") or p in skip_dirs for p in rel_parts):
        return None, is_video
    allowed_cfg = pcfg.get("video_exts", [".mp4", ".mov", ".m4v", ".webm"]) if is_video else pcfg.get("allowed_exts", [".jpg", ".jpeg", ".png", ".webp", ".bmp", ".heic"])
    allowed_exts = {("." + str(e).strip().lstrip(".")).lower() for e in allowed_cfg if str(e).strip()}
    if os.path.splitext(sub_rel)[1].lower() not in allowed_exts:
        return None, is_video
    cand_real = os.path.realpath(os.path.join(root_real, sub_rel))
    if not cand_real.startswith(root_real + os.sep) or not os.path.isfile(cand_real):
        return None, is_video
    return cand_real, is_video


def _find_motion_mp4_offset(src: str) -> int | None:
    """Finds the byte offset of an embedded MP4 trailer inside Motion Photos (e.g. MVIMG_*.jpg)."""
    if not src.lower().endswith((".jpg", ".jpeg")):
        return None
    try:
        sz = os.path.getsize(src)
        if sz < 256 * 1024:
            return None
        scan_tail = min(sz, 12 * 1024 * 1024)
        start_pos = sz - scan_tail
        with open(src, "rb") as f:
            f.seek(start_pos)
            buf = f.read(scan_tail)
        pos = 0
        while True:
            idx = buf.find(b"ftyp", pos)
            if idx < 0:
                return None
            if idx >= 4 and idx + 8 <= len(buf):
                box_sz = struct.unpack(">I", buf[idx - 4:idx])[0]
                brand = buf[idx + 4:idx + 8]
                if 16 <= box_sz <= 64 and brand in (b"mp42", b"isom", b"iso2", b"M4V ", b"mp41", b"qt  "):
                    return start_pos + idx - 4
            pos = idx + 4
    except Exception:
        return None


def extract_motion_photo_bytes(rel_encoded: str, pcfg: dict) -> bytes | None:
    src = resolve_media_file(rel_encoded, pcfg)
    if not src:
        return None
    offset = _find_motion_mp4_offset(src)
    if offset is None:
        return None
    try:
        with open(src, "rb") as f:
            f.seek(offset)
            return f.read()
    except OSError:
        return None


def _compute_dhash(img: Image.Image) -> str:
    """Computes a fast 64-bit difference hash (16 hex chars) for burst deduplication."""
    try:
        small = img.convert("L").resize((9, 8), Image.Resampling.BILINEAR)
        px = list(small.get_flattened_data()) if hasattr(small, "get_flattened_data") else list(small.getdata())
        bits = 0
        for row in range(8):
            off = row * 9
            for col in range(8):
                bits = (bits << 1) | (1 if px[off + col] > px[off + col + 1] else 0)
        return f"{bits:016x}"
    except Exception:
        return ""


def _analyze_pil_image(img: Image.Image, rel_norm: str, pcfg: dict) -> dict:
    """Extracts oriented size, smart focus point, dHash, and non-scenic document/screenshot heuristics."""
    w, h = img.size
    is_portrait = h > w
    dhash = _compute_dhash(img)

    # Smart focus anchor (focusX, focusY) using 48x48 RGB edge/skin saliency + upper-center prior
    focus_x = 0.5
    focus_y = 0.38 if is_portrait else 0.44
    mean_sat = 0.5
    vivid_ratio = 0.2
    paper_ratio = 0.0
    try:
        rgb = img.convert("RGB").resize((48, 48), Image.Resampling.BILINEAR)
        pixels = list(rgb.get_flattened_data()) if hasattr(rgb, "get_flattened_data") else list(rgb.getdata())
        cell_scores = [0.0] * 64
        sat_sum = 0.0
        vivid_cnt = 0
        paper_cnt = 0
        for y in range(48):
            cy = min(7, y // 6)
            for x in range(48):
                cx = min(7, x // 6)
                r, g, b = pixels[y * 48 + x]
                mx = max(r, g, b)
                mn = min(r, g, b)
                sat = (mx - mn) / float(mx) if mx > 0 else 0.0
                val = mx / 255.0
                sat_sum += sat
                if sat > 0.26 and mx > 45:
                    vivid_cnt += 1
                if sat < 0.14 and val > 0.55:
                    paper_cnt += 1
                edge = 0.0
                if x > 0:
                    pr, pg, pb = pixels[y * 48 + x - 1]
                    edge += (abs(r - pr) + abs(g - pg) + abs(b - pb)) / 765.0
                if y > 0:
                    ur, ug, ub = pixels[(y - 1) * 48 + x]
                    edge += (abs(r - ur) + abs(g - ug) + abs(b - ub)) / 765.0
                skin = 0.35 if (r > 95 and g > 45 and b > 25 and (r - g) > 12 and (r - b) > 20 and max(r, g, b) - min(r, g, b) > 15) else 0.0
                prior = 1.25 if (1 <= cx <= 6 and 1 <= cy <= 4) else 0.75
                cell_scores[cy * 8 + cx] += (edge * 0.8 + skin + sat * 0.25) * prior
        total_px = 48 * 48
        mean_sat = sat_sum / total_px
        vivid_ratio = vivid_cnt / total_px
        paper_ratio = paper_cnt / total_px

        sorted_cells = sorted(enumerate(cell_scores), key=lambda t: t[1], reverse=True)[:10]
        w_sum = sum(sc for _, sc in sorted_cells)
        if w_sum > 0:
            fx = sum(((idx % 8) + 0.5) / 8.0 * sc for idx, sc in sorted_cells) / w_sum
            fy = sum(((idx // 8) + 0.5) / 8.0 * sc for idx, sc in sorted_cells) / w_sum
            focus_x = round(max(0.18, min(0.82, fx)), 3)
            focus_y = round(max(0.16, min(0.76, fy)), 3)
    except Exception:
        pass

    non_scenic = False
    reason = ""
    rel_low = unquote(rel_norm or "").lower()
    keywords = [str(k).strip().lower() for k in (pcfg.get("non_scenic_keywords") or []) if str(k).strip()]
    for kw in keywords:
        if kw in rel_low:
            non_scenic = True
            reason = f"文件名/路径含「{kw}」"
            break
    if not non_scenic and w > 0 and h > 0:
        ratio = max(w / float(h), h / float(w))
        if ratio > 2.45 and min(w, h) < 1600:
            non_scenic = True
            reason = "超长截屏/拼接比例"
        elif min(w, h) < 360:
            non_scenic = True
            reason = "分辨率过低（缩略/表情图）"
        elif (mean_sat < 0.105 and vivid_ratio < 0.04) or (paper_ratio > 0.62 and vivid_ratio < 0.06):
            non_scenic = True
            reason = "疑似白底截图或证件/文档翻拍"

    return {
        "width": w,
        "height": h,
        "isPortrait": is_portrait,
        "focusX": focus_x,
        "focusY": focus_y,
        "dhash": dhash,
        "nonScenic": non_scenic,
        "nonScenicReason": reason,
    }


def _extract_ym_mmdd(captured_at: str) -> tuple[str, str]:
    m = re.search(r"((?:19|20)\d{2})[-_/]?(\d{2})[-_/]?(\d{2})", captured_at or "")
    if m:
        y, mo, d = int(m.group(1)), int(m.group(2)), int(m.group(3))
        if 1990 <= y <= 2035 and 1 <= mo <= 12 and 1 <= d <= 31:
            return f"{y:04d}-{mo:02d}", f"{mo:02d}{d:02d}"
    return "", ""


def _normalized_rel_from_input(rel_or_url: str, pcfg: dict) -> str:
    raw = rel_or_url.strip()
    if raw.startswith(("http://", "https://")):
        raw = urlparse(raw).path
    raw = unquote(raw).lstrip("/")
    web_prefix = str(pcfg.get("web_prefix", "/framepad-photos")).strip("/")
    if web_prefix and raw.startswith(web_prefix + "/"):
        raw = raw[len(web_prefix) + 1:]
    if raw.startswith("thumb/"):
        raw = raw[len("thumb/"):]
    return raw


def extract_media_metadata(rel_or_url: str, pcfg: dict) -> dict | None:
    src, is_video = resolve_any_media_file(rel_or_url, pcfg)
    if not src:
        return None
    rel_norm = _normalized_rel_from_input(rel_or_url, pcfg)
    st = os.stat(src)
    file_key = hashlib.sha1(f"{src}|{st.st_mtime_ns}".encode("utf-8")).hexdigest()
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                row = conn.execute("SELECT meta_json, rel_path, width FROM file_meta_cache WHERE file_key = ?", (file_key,)).fetchone()
                if row and row[0]:
                    cached = json.loads(row[0])
                    needs_visual = (not is_video) and (int(row[2] or 0) <= 0 or "focusX" not in cached or "dhash" not in cached or "nonScenic" not in cached)
                    if "hasMotion" not in cached or needs_visual or (not row[1] and rel_norm):
                        if "hasMotion" not in cached:
                            cached["hasMotion"] = (not is_video) and (_find_motion_mp4_offset(src) is not None)
                        if needs_visual:
                            try:
                                with Image.open(src) as im0:
                                    im0 = ImageOps.exif_transpose(im0)
                                    cached.update(_analyze_pil_image(im0, rel_norm, pcfg))
                            except Exception:
                                pass
                        ym, mmdd = _extract_ym_mmdd(cached.get("capturedAt") or "")
                        conn.execute(
                            "UPDATE file_meta_cache SET meta_json = ?, rel_path = ?, location_name = ?, width = ?, height = ?, is_portrait = ?, focus_x = ?, focus_y = ?, dhash = ?, non_scenic = ?, non_scenic_reason = ?, ym = ?, mmdd = ? WHERE file_key = ?",
                            (
                                json.dumps(cached, ensure_ascii=False),
                                rel_norm,
                                cached.get("locationName") or "",
                                int(cached.get("width") or 0),
                                int(cached.get("height") or 0),
                                1 if cached.get("isPortrait") else 0,
                                float(cached.get("focusX") if cached.get("focusX") is not None else 0.5),
                                float(cached.get("focusY") if cached.get("focusY") is not None else 0.42),
                                str(cached.get("dhash") or ""),
                                1 if cached.get("nonScenic") else 0,
                                str(cached.get("nonScenicReason") or ""),
                                ym,
                                mmdd,
                                file_key,
                            ),
                        )
                        conn.commit()
                    return cached
        except Exception:
            pass

    captured_at = ""
    camera = ""
    lat = None
    lon = None
    visual = {"width": 0, "height": 0, "isPortrait": False, "focusX": 0.5, "focusY": 0.42, "dhash": "", "nonScenic": False, "nonScenicReason": ""}

    if is_video:
        captured_at, lat, lon = _parse_mp4_meta(src)
    else:
        try:
            with Image.open(src) as raw_img:
                ex = raw_img.getexif()
                exif_ifd = ex.get_ifd(34665) if 34665 in ex else None
                raw_dt = (
                    (exif_ifd.get(36867) or exif_ifd.get(36868) if exif_ifd else None)
                    or ex.get(36867)
                    or ex.get(36868)
                    or ex.get(306)
                )
                if raw_dt:
                    dt_str = str(raw_dt).strip().replace("\x00", "")
                    if len(dt_str) >= 16:
                        captured_at = dt_str[:10].replace(":", "-") + " " + dt_str[11:16]
                    elif len(dt_str) >= 10:
                        captured_at = dt_str[:10].replace(":", "-")
                make = str(ex.get(271) or "").strip().replace("\x00", "")
                model = str(ex.get(272) or "").strip().replace("\x00", "")
                if model:
                    camera = model if (not make or make.lower() in model.lower()) else f"{make} {model}"
                gps = ex.get_ifd(34853) if 34853 in ex else None
                if gps and 2 in gps and 4 in gps:
                    lat = _dms_to_deg(gps.get(2), gps.get(1))
                    lon = _dms_to_deg(gps.get(4), gps.get(3))
                oriented = ImageOps.exif_transpose(raw_img)
                visual = _analyze_pil_image(oriented, rel_norm, pcfg)
        except Exception:
            pass

    if not captured_at:
        captured_at = _parse_filename_time(os.path.basename(src))
    if not captured_at:
        captured_at = datetime.datetime.fromtimestamp(st.st_mtime).strftime("%Y-%m-%d %H:%M")

    location_name = _reverse_geocode(lat, lon) if (lat is not None and lon is not None) else ""
    has_motion = (not is_video) and (_find_motion_mp4_offset(src) is not None)
    ym, mmdd = _extract_ym_mmdd(captured_at)
    meta = {
        "capturedAt": captured_at,
        "locationName": location_name,
        "cameraModel": camera,
        "lat": round(lat, 5) if lat is not None else None,
        "lon": round(lon, 5) if lon is not None else None,
        "hasMotion": has_motion,
        **visual,
    }
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                conn.execute(
                    "INSERT OR REPLACE INTO file_meta_cache(file_key, meta_json, updated_at, rel_path, location_name, width, height, is_portrait, focus_x, focus_y, dhash, non_scenic, non_scenic_reason, ym, mmdd) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    (
                        file_key,
                        json.dumps(meta, ensure_ascii=False),
                        time.time(),
                        rel_norm,
                        location_name,
                        int(visual.get("width") or 0),
                        int(visual.get("height") or 0),
                        1 if visual.get("isPortrait") else 0,
                        float(visual.get("focusX") or 0.5),
                        float(visual.get("focusY") or 0.42),
                        str(visual.get("dhash") or ""),
                        1 if visual.get("nonScenic") else 0,
                        str(visual.get("nonScenicReason") or ""),
                        ym,
                        mmdd,
                    ),
                )
                conn.commit()
        except Exception:
            pass
    return meta


def list_cached_cities(limit: int = 30) -> list[dict]:
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                rows = conn.execute(
                    "SELECT location_name, COUNT(*) AS cnt FROM file_meta_cache "
                    "WHERE location_name != '' AND rel_path != '' "
                    "GROUP BY location_name ORDER BY cnt DESC LIMIT ?",
                    (limit,),
                ).fetchall()
                return [{"name": r[0], "count": r[1]} for r in rows]
        except Exception:
            return []


def lookup_paths_by_location(loc_query: str) -> set[str]:
    q = (loc_query or "").strip()
    if not q:
        return set()
    q_esc = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                rows = conn.execute(
                    "SELECT rel_path FROM file_meta_cache WHERE location_name LIKE ? ESCAPE '\\' AND rel_path != ''",
                    (f"%{q_esc}%",),
                ).fetchall()
                return {str(r[0]) for r in rows if r[0]}
        except Exception:
            return set()


def deal_shuffle_deck(entries: list[str], count: int, deck_key: str) -> tuple[list[str], int, int]:
    """Deals the next `count` unseen items from a persistent per-client shuffled deck."""
    total = len(entries)
    if total == 0 or count <= 0:
        return [], 0, total
    take_n = min(count, total)
    with _DECK_LOCK:
        state = _DECK_CACHE.get(deck_key)
        if state is None:
            with _GEO_LOCK:
                try:
                    with closing(_geo_db()) as conn:
                        row = conn.execute(
                            "SELECT seed, cursor, total FROM deck_state WHERE deck_key = ?",
                            (deck_key,),
                        ).fetchone()
                        if row:
                            state = (int(row[0]), int(row[1]), int(row[2]))
                except Exception:
                    state = None

        seed, cursor, prev_total = state if state else (0, 0, 0)
        if seed <= 0 or cursor >= total:
            seed = random.SystemRandom().randint(1, 2_147_483_647)
            cursor = 0
        elif prev_total != total:
            cursor = min(cursor, max(0, total - 1))

        idx_list = list(range(total))
        random.Random(seed).shuffle(idx_list)
        chosen_idx = idx_list[cursor : cursor + take_n]
        next_cursor = cursor + len(chosen_idx)

        if len(_DECK_CACHE) > 256:
            _DECK_CACHE.clear()
        _DECK_CACHE[deck_key] = (seed, next_cursor, total)
        with _GEO_LOCK:
            try:
                with closing(_geo_db()) as conn:
                    conn.execute(
                        "INSERT OR REPLACE INTO deck_state(deck_key, seed, cursor, total, updated_at) VALUES (?, ?, ?, ?, ?)",
                        (deck_key, seed, next_cursor, total, time.time()),
                    )
                    conn.commit()
            except Exception:
                pass

        return [entries[i] for i in chosen_idx], next_cursor, total


def _record_bad_media(rel_norm: str, reason: str) -> None:
    if not rel_norm:
        return
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                conn.execute(
                    "INSERT OR REPLACE INTO bad_media(rel_path, reason, updated_at) VALUES (?, ?, ?)",
                    (rel_norm, reason[:200], time.time()),
                )
                conn.commit()
        except Exception:
            pass


def _load_bad_media_set() -> set[str]:
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                rows = conn.execute("SELECT rel_path FROM bad_media").fetchall()
                return {str(r[0]) for r in rows if r[0]}
        except Exception:
            return set()


def get_key_lock(key: str) -> threading.Lock:
    with _KEY_LOCKS_GUARD:
        lock = _KEY_LOCKS.get(key)
        if lock is None:
            if len(_KEY_LOCKS) > 1024:
                stale = [k for k, lk in _KEY_LOCKS.items() if not lk.locked()][:512]
                for k in stale:
                    _KEY_LOCKS.pop(k, None)
            lock = threading.Lock()
            _KEY_LOCKS[key] = lock
        return lock


def _walk_roots(roots: list[str], prefix_base: str, skip_dirs: set[str], allowed_exts: set[str]) -> tuple[list[str], dict[str, int]]:
    entries = []
    counts = {}
    for idx, root_dir in enumerate(roots):
        prefix = prefix_base if idx == 0 else f"{prefix_base}-{idx}"
        cnt = 0
        if not os.path.isdir(root_dir):
            counts[root_dir] = 0
            continue
        for root, dirs, files in os.walk(root_dir):
            dirs[:] = sorted(d for d in dirs if not d.startswith(".") and d not in skip_dirs)
            rel_dir = os.path.relpath(root, root_dir)
            for name in sorted(files):
                if name.startswith("."):
                    continue
                ext = os.path.splitext(name)[1].lower()
                if ext not in allowed_exts:
                    continue
                rel = name if rel_dir == "." else os.path.join(rel_dir, name)
                rel_posix = rel.replace(os.sep, "/")
                entries.append(f"{prefix}/{quote(rel_posix, safe='/')}")
                cnt += 1
        counts[root_dir] = cnt
    return entries, counts


def _write_lines_atomic(path: str, lines: list[str]) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    tmp = f"{path}.{os.getpid()}.tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        for item in lines:
            f.write(item + "\n")
    os.replace(tmp, path)


def scan_catalog() -> dict:
    started = time.time()
    cfg = ensure_config().get("photo", {})
    roots = [str(r).rstrip("/") for r in cfg.get("roots", ["/media/photo"]) if str(r).strip()]
    video_roots = [str(r).rstrip("/") for r in cfg.get("video_roots", ["/media/video"]) if str(r).strip()]
    skip_dirs = {str(d).strip() for d in cfg.get("skip_dirs", []) if str(d).strip()}
    allowed_exts = {
        (e if e.startswith(".") else "." + e).lower()
        for e in cfg.get("allowed_exts", [".jpg", ".jpeg", ".png", ".webp", ".bmp", ".heic"])
        if str(e).strip()
    }
    video_exts = {
        (e if e.startswith(".") else "." + e).lower()
        for e in cfg.get("video_exts", [".mp4", ".mov", ".m4v", ".webm"])
        if str(e).strip()
    }

    photo_entries, per_root_counts = _walk_roots(roots, "media", skip_dirs, allowed_exts)
    _write_lines_atomic(CATALOG_PATH, photo_entries)

    video_entries, per_video_counts = _walk_roots(video_roots, "video", skip_dirs, video_exts)
    _write_lines_atomic(VIDEO_CATALOG_PATH, video_entries)

    meta = {
        "total_count": len(photo_entries),
        "video_count": len(video_entries),
        "per_root_counts": {**per_root_counts, **per_video_counts},
        "last_scan_at": time.time(),
        "duration_sec": round(time.time() - started, 2),
        "catalog_bytes": os.path.getsize(CATALOG_PATH),
    }
    tmp_meta = f"{META_PATH}.{os.getpid()}.tmp"
    with open(tmp_meta, "w", encoding="utf-8") as f:
        json.dump(meta, f, ensure_ascii=False, indent=2)
    os.replace(tmp_meta, META_PATH)
    return meta


def maybe_evict_thumbs(max_mb: int) -> None:
    global _LAST_EVICT_AT
    now = time.time()
    if max_mb <= 0 or now - _LAST_EVICT_AT < 60:
        return
    if not _EVICT_LOCK.acquire(blocking=False):
        return
    try:
        _LAST_EVICT_AT = now
        if not os.path.isdir(THUMB_DIR):
            return
        files = []
        total_bytes = 0
        for root, _, names in os.walk(THUMB_DIR):
            for name in names:
                if name.endswith(".tmp"):
                    continue
                fp = os.path.join(root, name)
                try:
                    st = os.stat(fp)
                    files.append((st.st_mtime, st.st_size, fp))
                    total_bytes += st.st_size
                except OSError:
                    pass
        limit_bytes = max_mb * 1024 * 1024
        if total_bytes <= limit_bytes:
            return
        target = int(limit_bytes * 0.85)
        files.sort(key=lambda x: x[0])
        for _, sz, fp in files:
            if total_bytes <= target:
                break
            try:
                os.remove(fp)
                total_bytes -= sz
            except OSError:
                pass
    finally:
        _EVICT_LOCK.release()


def resolve_media_file(rel_encoded: str, pcfg: dict) -> str | None:
    rel_clean = rel_encoded.lstrip("/")
    parts = rel_clean.split("/", 1)
    if len(parts) != 2:
        return None
    seg, sub_encoded = parts
    roots = [str(r).rstrip("/") for r in pcfg.get("roots", ["/media/photo"]) if str(r).strip()]
    if seg == "media":
        idx = 0
    elif seg.startswith("media-") and seg[6:].isdigit():
        idx = int(seg[6:])
    else:
        return None
    if idx < 0 or idx >= len(roots):
        return None
    root_real = os.path.realpath(roots[idx])
    sub_rel = unquote(sub_encoded).lstrip("/")
    skip_dirs = {str(x) for x in pcfg.get("skip_dirs", [])}
    rel_parts = [p for p in sub_rel.replace("\\", "/").split("/") if p]
    if any(p.startswith(".") or p in skip_dirs for p in rel_parts):
        return None
    allowed_exts = {("." + str(e).strip().lstrip(".")).lower() for e in pcfg.get("allowed_exts", [".jpg", ".jpeg", ".png", ".webp", ".bmp", ".heic"]) if str(e).strip()}
    ext = os.path.splitext(sub_rel)[1].lower()
    if ext not in allowed_exts:
        return None
    cand_real = os.path.realpath(os.path.join(root_real, sub_rel))
    if not cand_real.startswith(root_real + os.sep):
        return None
    if not os.path.isfile(cand_real):
        return None
    return cand_real


def _extract_video_poster_vaapi(src: str, dst_jpg: str, max_w: int = 1280) -> bool:
    """Extract a JPEG poster frame using ffmpeg VAAPI hwaccel when enabled, falling back to CPU."""
    import shutil, subprocess
    ff = shutil.which("ffmpeg")
    if not ff:
        return False
    try:
        use_vaapi = bool((ensure_config().get("ai") or {}).get("vaapi_transcode", True))
    except Exception:
        use_vaapi = True
    scale_expr = f"scale='min({min(max_w, 1280)},iw)':-2"
    cmds: list[list[str]] = []
    if use_vaapi and os.path.exists("/dev/dri/renderD128"):
        cmds.append([
            ff, "-y", "-hide_banner", "-loglevel", "error",
            "-hwaccel", "vaapi", "-hwaccel_device", "/dev/dri/renderD128",
            "-ss", "1.0", "-i", src,
            "-frames:v", "1", "-vf", scale_expr, "-q:v", "4", dst_jpg,
        ])
    cmds.append([
        ff, "-y", "-hide_banner", "-loglevel", "error",
        "-ss", "1.0", "-i", src,
        "-frames:v", "1", "-vf", scale_expr, "-q:v", "4", dst_jpg,
    ])
    for cmd in cmds:
        try:
            r = subprocess.run(cmd, capture_output=True, timeout=18)
            if r.returncode == 0 and os.path.isfile(dst_jpg) and os.path.getsize(dst_jpg) > 512:
                return True
        except Exception:
            continue
    return False


def _bucket_thumb_width(req_w: int | None, cfg_max_w: int) -> int:
    if not req_w or req_w <= 0:
        return cfg_max_w
    for b in (480, 720, 1280, 2048, 3840):
        if req_w <= b:
            return min(b, cfg_max_w)
    return cfg_max_w


def get_or_build_thumb(rel_encoded: str, pcfg: dict, req_w: int | None = None, prefer_webp: bool = False) -> tuple[bytes, str] | None:
    src, _ = resolve_any_media_file(rel_encoded, pcfg)
    if not src:
        return None
    st = os.stat(src)
    cfg_max_w = max(480, min(3840, int(pcfg.get("thumb_max_width", 2048) or 2048)))
    max_w = _bucket_thumb_width(req_w, cfg_max_w)
    quality = max(50, min(95, int(pcfg.get("thumb_quality", 84) or 84)))
    ext_low = os.path.splitext(src)[1].lower()
    is_vid_file = ext_low in (".mp4", ".mov", ".m4v", ".webm", ".mkv", ".avi")
    use_webp = bool(prefer_webp and not is_vid_file)
    fmt_tag = "webp" if use_webp else "jpg"
    mime_out = "image/webp" if use_webp else "image/jpeg"
    key = hashlib.sha1(f"{src}|{st.st_mtime_ns}|{max_w}|{quality}|{fmt_tag}".encode("utf-8")).hexdigest()
    thumb_path = os.path.join(THUMB_DIR, key[:2], f"{key}.{fmt_tag}")

    if os.path.isfile(thumb_path):
        try:
            os.utime(thumb_path, None)
            with open(thumb_path, "rb") as f:
                return f.read(), mime_out
        except FileNotFoundError:
            pass

    lock = get_key_lock(key)
    with lock:
        if os.path.isfile(thumb_path):
            try:
                with open(thumb_path, "rb") as f:
                    return f.read(), mime_out
            except FileNotFoundError:
                pass
        tmp = f"{thumb_path}.{os.getpid()}.{threading.get_ident()}.tmp"
        try:
            os.makedirs(os.path.dirname(thumb_path), exist_ok=True)
            if is_vid_file:
                tmp_jpg = tmp + ".jpg"
                if not _extract_video_poster_vaapi(src, tmp_jpg, max_w=max_w):
                    return None
                os.replace(tmp_jpg, thumb_path)
                maybe_evict_thumbs(int(pcfg.get("thumb_cache_max_mb", 512) or 512))
                with open(thumb_path, "rb") as f:
                    return f.read(), "image/jpeg"
            with Image.open(src) as img:
                img = ImageOps.exif_transpose(img)
                if img.mode not in ("RGB", "L"):
                    img = img.convert("RGB")
                elif img.mode == "L":
                    img = img.convert("RGB")
                vis = _analyze_pil_image(img, unquote(rel_encoded).lstrip("/"), pcfg)
                if max(img.size) > max_w:
                    img.thumbnail((max_w, max_w), Image.Resampling.LANCZOS)
                if use_webp:
                    img.save(tmp, format="WEBP", quality=max(60, quality - 4), method=4)
                else:
                    img.save(tmp, format="JPEG", quality=quality, optimize=True, progressive=True)
            os.replace(tmp, thumb_path)
            maybe_evict_thumbs(int(pcfg.get("thumb_cache_max_mb", 512) or 512))
            if vis.get("nonScenic"):
                rel_n = unquote(rel_encoded).lstrip("/")
                with _GEO_LOCK:
                    try:
                        with closing(_geo_db()) as conn:
                            rows = conn.execute(
                                "SELECT file_key, meta_json FROM file_meta_cache WHERE rel_path = ? ORDER BY updated_at DESC LIMIT 1",
                                (rel_n,),
                            ).fetchall()
                            if rows:
                                fk, mj = rows[0]
                                meta_obj = json.loads(mj) if mj else {}
                                meta_obj.update({
                                    "nonScenic": True,
                                    "nonScenicReason": vis.get("nonScenicReason") or "",
                                    "width": int(vis.get("width") or 0),
                                    "height": int(vis.get("height") or 0),
                                    "isPortrait": bool(vis.get("isPortrait")),
                                    "focusX": float(vis.get("focusX") or 0.5),
                                    "focusY": float(vis.get("focusY") or 0.42),
                                    "dhash": str(vis.get("dhash") or ""),
                                })
                                conn.execute(
                                    "UPDATE file_meta_cache SET meta_json = ?, non_scenic = 1, non_scenic_reason = ?, width = ?, height = ?, is_portrait = ?, focus_x = ?, focus_y = ?, dhash = ? WHERE file_key = ?",
                                    (
                                        json.dumps(meta_obj, ensure_ascii=False),
                                        vis.get("nonScenicReason") or "",
                                        int(vis.get("width") or 0),
                                        int(vis.get("height") or 0),
                                        1 if vis.get("isPortrait") else 0,
                                        float(vis.get("focusX") or 0.5),
                                        float(vis.get("focusY") or 0.42),
                                        str(vis.get("dhash") or ""),
                                        fk,
                                    ),
                                )
                            conn.commit()
                    except Exception:
                        pass
            with open(thumb_path, "rb") as f:
                return f.read(), mime_out
        except Exception as exc:
            try:
                if os.path.exists(tmp):
                    os.remove(tmp)
            except OSError:
                pass
            _record_bad_media(unquote(rel_encoded).lstrip("/"), str(exc))
            return None


class CatalogCache:
    def __init__(self) -> None:
        self._lock = threading.Lock()
        self._mtime = -1.0
        self._vmtime = -1.0
        self._cfg_mtime = -1.0
        self._cfg: dict = {}
        self._items: list[str] = []
        self._videos: list[str] = []

    def get_state(self) -> tuple[list[str], list[str], dict]:
        cfg_mtime = get_config_mtime()
        try:
            st_mtime = os.stat(CATALOG_PATH).st_mtime
        except FileNotFoundError:
            st_mtime = -1.0
        try:
            v_mtime = os.stat(VIDEO_CATALOG_PATH).st_mtime
        except FileNotFoundError:
            v_mtime = -1.0

        with self._lock:
            if cfg_mtime != self._cfg_mtime or not self._cfg:
                self._cfg = ensure_config().get("photo", {})
                self._cfg_mtime = cfg_mtime
            if st_mtime > 0 and st_mtime != self._mtime:
                with open(CATALOG_PATH, "r", encoding="utf-8") as f:
                    self._items = [line.strip() for line in f if line.strip()]
                self._mtime = st_mtime
            elif st_mtime < 0 and self._items:
                self._items = []
                self._mtime = -1.0
            if v_mtime > 0 and v_mtime != self._vmtime:
                with open(VIDEO_CATALOG_PATH, "r", encoding="utf-8") as f:
                    self._videos = [line.strip() for line in f if line.strip()]
                self._vmtime = v_mtime
            elif v_mtime < 0 and self._videos:
                self._videos = []
                self._vmtime = -1.0
            return list(self._items), list(self._videos), self._cfg


CACHE = CatalogCache()


def warm_thumbs_async(rels: list[str], pcfg: dict) -> None:
    for rel in rels:
        try:
            get_or_build_thumb(rel, pcfg)
            extract_media_metadata(rel, pcfg)
        except Exception:
            pass


def _load_shared_state_maps() -> tuple[set[str], set[str], set[str], dict[str, str]]:
    favs: set[str] = set()
    hidden: set[str] = set()
    allow_scenic: set[str] = set()
    captions: dict[str, str] = {}
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                rows = conn.execute(
                    "SELECT rel_key, is_favorite, is_hidden, allow_scenic, caption FROM shared_photo_state"
                ).fetchall()
                for rk, is_f, is_h, allow_s, cap in rows:
                    if not rk:
                        continue
                    if is_f:
                        favs.add(rk)
                    if is_h:
                        hidden.add(rk)
                    if allow_s:
                        allow_scenic.add(rk)
                    if cap:
                        captions[rk] = cap
        except Exception:
            pass
    return favs, hidden, allow_scenic, captions


def _load_non_scenic_set(allow_scenic: set[str] | None = None) -> set[str]:
    out: set[str] = set()
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                rows = conn.execute(
                    "SELECT rel_path FROM file_meta_cache WHERE non_scenic = 1 AND rel_path != ''"
                ).fetchall()
                for (rp,) in rows:
                    if rp and (not allow_scenic or rp not in allow_scenic):
                        out.add(rp)
        except Exception:
            pass
    return out


def _load_meta_map_by_rel(rels: list[str]) -> dict[str, dict]:
    norms = [unquote(r).lstrip("/") for r in rels if r]
    if not norms:
        return {}
    out: dict[str, dict] = {}
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                for idx in range(0, len(norms), 400):
                    chunk = norms[idx:idx + 400]
                    qmarks = ",".join("?" for _ in chunk)
                    rows = conn.execute(
                        f"SELECT rel_path, meta_json FROM file_meta_cache WHERE rel_path IN ({qmarks}) ORDER BY updated_at ASC",
                        chunk,
                    ).fetchall()
                    for rp, mj in rows:
                        if rp and mj:
                            try:
                                out[rp] = json.loads(mj)
                            except Exception:
                                pass
        except Exception:
            pass
    return out


def _dhash_distance(h1: str, h2: str) -> int:
    if not h1 or not h2 or len(h1) != len(h2):
        return 64
    try:
        return (int(h1, 16) ^ int(h2, 16)).bit_count()
    except Exception:
        return 64


def _collapse_burst_entries(entries: list[str], meta_map: dict[str, dict], fav_set: set[str]) -> tuple[list[str], dict[str, str]]:
    """Removes near-duplicate burst shots while preserving favorites."""
    kept: list[str] = []
    burst_groups: dict[str, str] = {}
    recent_hashes: list[tuple[str, str, str, str]] = []  # (rel_norm, dhash, ts_sec, folder)
    for rel in entries:
        rn = unquote(rel).lstrip("/")
        m = meta_map.get(rn) or {}
        dh = str(m.get("dhash") or "")
        cap_at = str(m.get("capturedAt") or "")
        folder = rn.rsplit("/", 1)[0] if "/" in rn else ""
        is_fav = rn in fav_set
        dup_of = None
        if dh and not is_fav:
            for prev_rn, prev_dh, prev_cap, prev_folder in recent_hashes[-24:]:
                if prev_folder == folder and _dhash_distance(dh, prev_dh) <= 6:
                    dup_of = prev_rn
                    break
                if prev_folder == folder and cap_at and prev_cap and cap_at[:16] == prev_cap[:16] and _dhash_distance(dh, prev_dh) <= 12:
                    dup_of = prev_rn
                    break
        if dup_of:
            continue
        kept.append(rel)
        if dh:
            recent_hashes.append((rn, dh, cap_at, folder))
            burst_groups[rn] = dh[:6]
    return kept, burst_groups


def _build_mmdd_window(mmdd_clean: str, window_days: int) -> set[str]:
    if len(mmdd_clean) != 4:
        return set()
    mm, dd = int(mmdd_clean[:2]), int(mmdd_clean[2:])
    try:
        anchor = datetime.date(2024, mm, dd)  # leap year covers 02-29 safely
    except ValueError:
        return {mmdd_clean}
    out = set()
    for delta in range(-max(0, window_days), max(0, window_days) + 1):
        d = anchor + datetime.timedelta(days=delta)
        out.add(d.strftime("%m%d"))
    return out


def _get_active_pin(client_id: str) -> dict | None:
    now = time.time()
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                row = conn.execute(
                    "SELECT target_client, media_rel, media_url, caption, sender, expires_at FROM pinned_frame WHERE (target_client = ? OR target_client = 'all') AND expires_at > ? ORDER BY CASE WHEN target_client = ? THEN 0 ELSE 1 END, expires_at DESC LIMIT 1",
                    (client_id, now, client_id),
                ).fetchone()
                if row:
                    return {
                        "targetClient": row[0],
                        "mediaRel": row[1],
                        "mediaUrl": row[2],
                        "caption": row[3] or "",
                        "sender": row[4] or "家人",
                        "expiresAt": row[5],
                    }
        except Exception:
            pass
    return None


def _list_bgm_tracks(pcfg: dict) -> list[dict]:
    roots = [str(r).rstrip("/") for r in (pcfg.get("bgm_roots") or []) if str(r).strip()]
    local_bgm = os.path.join(CACHE_DIR, "bgm")
    all_roots = roots + ([local_bgm] if os.path.isdir(local_bgm) else [])
    skip_dirs = {str(x) for x in pcfg.get("skip_dirs", [])}
    exts = {".mp3", ".m4a", ".ogg", ".wav", ".flac", ".aac"}
    tracks = []
    for r_idx, root in enumerate(all_roots):
        if not os.path.isdir(root):
            continue
        root_real = os.path.realpath(root)
        for dp, dns, fns in os.walk(root):
            dns[:] = [d for d in dns if not d.startswith(".") and d not in skip_dirs]
            for fn in sorted(fns):
                if fn.startswith(".") or os.path.splitext(fn)[1].lower() not in exts:
                    continue
                full_p = os.path.realpath(os.path.join(dp, fn))
                if not full_p.startswith(root_real + os.sep):
                    continue
                rel = os.path.relpath(full_p, root_real).replace(os.sep, "/")
                tracks.append({"name": os.path.splitext(fn)[0], "rel": f"{r_idx}/{quote(rel, safe='/')}", "path": full_p})
    return tracks[:200]


def _build_stories_and_timeline(items: list[str], pcfg: dict) -> tuple[list[dict], list[dict]]:
    """Aggregates memory stories and year-month timeline buckets from metadata cache + filenames."""
    meta_map = _load_meta_map_by_rel(items)
    favs, _, _, _ = _load_shared_state_maps()
    buckets_cnt: dict[str, int] = {}
    story_groups: dict[tuple[str, str], list[str]] = {}

    for rel in items:
        rn = unquote(rel).lstrip("/")
        m = meta_map.get(rn) or {}
        cap = str(m.get("capturedAt") or "") or _parse_filename_time(os.path.basename(rn))
        ym, _ = _extract_ym_mmdd(cap)
        if not ym:
            ym_m = re.search(r"(?:^|[^0-9])(199\d|20[0-2]\d|203[0-5])[-_/](0[1-9]|1[0-2])(?:[^0-9]|$)", rn)
            if ym_m:
                ym = f"{ym_m.group(1)}-{ym_m.group(2)}"
        loc = str(m.get("locationName") or "").strip()
        if ym:
            buckets_cnt[ym] = buckets_cnt.get(ym, 0) + 1
            loc_key = loc.split(" · ")[0].strip() if loc else ""
            if loc_key:
                story_groups.setdefault((ym, loc_key), []).append(rel)

    buckets = [{"ym": k, "count": v} for k, v in sorted(buckets_cnt.items(), reverse=True)]
    stories = []
    if favs:
        stories.append({
            "id": "favorites",
            "title": "★ 全屋全家最爱收藏",
            "subtitle": f"{len(favs)} 项家庭珍藏",
            "yearMonth": "",
            "locationName": "",
            "count": len(favs),
            "coverRel": next(iter(favs), ""),
            "filterExpr": "★",
        })
    stories.append({
        "id": "on_this_day",
        "title": "🕰 那年今日回忆精选",
        "subtitle": "历年同日 ±3 天回忆",
        "yearMonth": "",
        "locationName": "",
        "count": 0,
        "coverRel": "",
        "filterExpr": "on_this_day",
    })
    ranked = sorted(story_groups.items(), key=lambda kv: (len(kv[1]), kv[0][0]), reverse=True)[:24]
    for (ym, loc), rels in ranked:
        if len(rels) < 2:
            continue
        stories.append({
            "id": f"story:{ym}:{loc}",
            "title": f"{ym} · {loc}",
            "subtitle": f"{len(rels)} 张记忆瞬间",
            "yearMonth": ym,
            "locationName": loc,
            "count": len(rels),
            "coverRel": rels[0],
            "filterExpr": f"ym:{ym}|loc:{loc}",
        })
    return stories, buckets


def interleave_media(photo_urls: list[str], video_urls: list[str]) -> list[str]:
    if not video_urls:
        return photo_urls
    if not photo_urls:
        return video_urls
    step = max(1, len(photo_urls) // len(video_urls))
    out: list[str] = []
    vi = 0
    for idx, p in enumerate(photo_urls):
        out.append(p)
        if (idx + 1) % step == 0 and vi < len(video_urls):
            out.append(video_urls[vi])
            vi += 1
    while vi < len(video_urls):
        out.append(video_urls[vi])
        vi += 1
    return out


def filter_catalog_entries(
    entries: list[str],
    q: str = "",
    mmdd: str = "",
    loc: str = "",
    bad_set: set[str] | None = None,
    window_days: int = 3,
    ym: str = "",
    non_scenic_set: set[str] | None = None,
    non_scenic_keywords: list[str] | None = None,
    fav_only_set: set[str] | None = None,
    allow_scenic_set: set[str] | None = None,
) -> list[str]:
    out = entries
    if bad_set:
        out = [rel for rel in out if unquote(rel).lstrip("/") not in bad_set]
    if non_scenic_set is not None or non_scenic_keywords:
        kws = [k.lower() for k in (non_scenic_keywords or []) if k]
        ns = non_scenic_set or set()
        allowed = allow_scenic_set or set()
        out = [
            rel for rel in out
            if (unquote(rel).lstrip("/") in allowed)
            or (
                (unquote(rel).lstrip("/") not in ns)
                and (not kws or not any(kw in unquote(rel).lower() for kw in kws))
            )
        ]
    if fav_only_set is not None:
        out = [rel for rel in out if unquote(rel).lstrip("/") in fav_only_set]
    q_norm = (q or "").strip().lower()
    if q_norm:
        out = [rel for rel in out if q_norm in unquote(rel).lower()]
    ym_clean = (ym or "").strip()
    if ym_clean:
        meta_ym = _load_meta_map_by_rel(out) if len(out) <= 8000 else {}
        ym_pat = re.compile(rf"(?:^|[^0-9]){re.escape(ym_clean[:4])}[-_/]?{re.escape(ym_clean[5:7])}(?:[^0-9]|$)") if len(ym_clean) >= 7 else None
        filtered_ym = []
        for rel in out:
            rn = unquote(rel).lstrip("/")
            cap = str((meta_ym.get(rn) or {}).get("capturedAt") or "")
            if cap.startswith(ym_clean) or (ym_pat and ym_pat.search(rn)):
                filtered_ym.append(rel)
        out = filtered_ym
    mmdd_clean = re.sub(r"[^0-9]", "", mmdd or "")
    if len(mmdd_clean) == 4:
        win_set = _build_mmdd_window(mmdd_clean, window_days)
        alts = "|".join(f"{w[:2]}[-_/]?{w[2:]}" for w in sorted(win_set))
        pat = re.compile(rf"(?:19|20)\d{{2}}[-_/]?(?:{alts})(?:[^0-9]|$)")
        out = [rel for rel in out if pat.search(unquote(rel))]
    loc_clean = (loc or "").strip()
    if loc_clean:
        matched_rels = lookup_paths_by_location(loc_clean)
        loc_low = loc_clean.lower()
        out = [rel for rel in out if (unquote(rel).lstrip("/") in matched_rels) or (loc_low in unquote(rel).lower())]
    return out


class PhotoIndexHandler(BaseHTTPRequestHandler):
    def log_message(self, format: str, *args) -> None:
        return

    def _send_json(self, obj: dict | list, status: int = 200, cache_sec: int = 0) -> None:
        payload = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.send_header("Cache-Control", f"public, max-age={cache_sec}" if cache_sec > 0 else "no-store")
        self.end_headers()
        self.wfile.write(payload)

    def _read_json(self, max_bytes: int = 40 * 1024 * 1024) -> dict:
        try:
            ln = int(self.headers.get("Content-Length", "0") or 0)
        except ValueError as exc:
            raise ValueError("invalid Content-Length") from exc
        if ln <= 0 or ln > max_bytes:
            raise ValueError("request body empty or exceeds limit")
        raw = self.rfile.read(ln)
        return json.loads(raw.decode("utf-8"))

    def _send_range_bytes(self, data: bytes, content_type: str, cache_header: str) -> None:
        total = len(data)
        range_hdr = (self.headers.get("Range") or "").strip()
        if range_hdr.startswith("bytes="):
            spec = range_hdr[6:].split(",", 1)[0].strip()
            if "-" in spec:
                s_str, e_str = spec.split("-", 1)
                start = int(s_str) if s_str else max(0, total - int(e_str or 0))
                end = int(e_str) if (s_str and e_str) else total - 1
                end = min(end, total - 1)
                if 0 <= start <= end < total:
                    chunk = data[start:end + 1]
                    self.send_response(206)
                    self.send_header("Content-Type", content_type)
                    self.send_header("Accept-Ranges", "bytes")
                    self.send_header("Content-Range", f"bytes {start}-{end}/{total}")
                    self.send_header("Content-Length", str(len(chunk)))
                    self.send_header("Cache-Control", cache_header)
                    self.end_headers()
                    self.wfile.write(chunk)
                    return
        self.send_response(200)
        self.send_header("Content-Type", content_type)
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Length", str(total))
        self.send_header("Cache-Control", cache_header)
        self.end_headers()
        self.wfile.write(data)

    def _base_prefix(self) -> tuple[str, str, str]:
        host = (
            self.headers.get("X-Forwarded-Host")
            or self.headers.get("Host")
            or socket.gethostname()
        )
        proto = self.headers.get("X-Forwarded-Proto") or "http"
        prefix = (self.headers.get("X-Forwarded-Prefix") or "").rstrip("/")
        return proto, host, prefix

    def _build_media_item(
        self,
        rel_encoded: str,
        is_video: bool,
        use_thumb: bool,
        proto: str,
        host: str,
        prefix: str,
        meta_map: dict[str, dict],
        fav_set: set[str],
        captions: dict[str, str],
        burst_groups: dict[str, str],
    ) -> dict:
        norm = rel_encoded if (rel_encoded.startswith("media") or rel_encoded.startswith("video")) else ("video/" if is_video else "media/") + rel_encoded.lstrip("/")
        rn = unquote(norm).lstrip("/")
        m = meta_map.get(rn) or {}
        url = f"{proto}://{host}{prefix}/{norm}" if is_video else f"{proto}://{host}{prefix}{'/thumb/' if use_thumb else '/'}{norm}"
        thumb_url = f"{proto}://{host}{prefix}/thumb/{norm}" if is_video else url
        transcode_url = ""
        if is_video:
            transcode_url = f"{proto}://{host}{prefix}/media/transcode?rel={quote(rn, safe='')}&h=720&t=30&mute=0"
        has_motion = bool(m.get("hasMotion"))
        motion_url = f"{proto}://{host}{prefix}/motion/{norm}" if (not is_video and has_motion) else ""
        parts = [p for p in rn.split("/") if p]
        title = os.path.basename(rn)
        subtitle = parts[-2] if len(parts) >= 2 else ("视频库" if is_video else "网络相册")
        cap_at = str(m.get("capturedAt") or "") or _parse_filename_time(title)
        return {
            "rel": rn,
            "url": url,
            "thumbUrl": thumb_url,
            "transcodeUrl": transcode_url,
            "title": title,
            "subtitle": subtitle,
            "mediaType": "VIDEO" if is_video else "IMAGE",
            "capturedAt": cap_at,
            "locationName": str(m.get("locationName") or ""),
            "cameraModel": str(m.get("cameraModel") or ""),
            "hasMotion": has_motion,
            "motionUrl": motion_url,
            "width": int(m.get("width") or 0),
            "height": int(m.get("height") or 0),
            "isPortrait": bool(m.get("isPortrait")),
            "focusX": float(m.get("focusX") if m.get("focusX") is not None else 0.5),
            "focusY": float(m.get("focusY") if m.get("focusY") is not None else 0.42),
            "caption": captions.get(rn, ""),
            "isFavorite": rn in fav_set,
            "burstGroup": burst_groups.get(rn, ""),
        }

    def _sample_feed(self, items: list[str], videos: list[str], pcfg: dict, qs: dict) -> dict:
        default_limit = int(pcfg.get("default_limit", 500) or 500)
        try:
            limit = int(qs.get("limit", [str(default_limit)])[0])
        except ValueError:
            limit = default_limit
        limit = max(1, min(limit, 500))
        order = qs.get("order", [str(pcfg.get("default_sort", "shuffle"))])[0].lower()
        use_thumb = bool(pcfg.get("thumb_enabled", True)) and qs.get("raw", ["0"])[0] != "1"

        video_q = qs.get("video", [None])[0]
        video_enabled = bool(pcfg.get("video_enabled", True)) if video_q is None else (video_q == "1")
        ratio_pct = max(0, min(100, int(pcfg.get("video_ratio_pct", 15) or 0))) if video_enabled else 0
        if not videos:
            ratio_pct = 0

        v_target = int(round(limit * ratio_pct / 100.0)) if ratio_pct > 0 else 0
        if ratio_pct > 0 and v_target == 0 and limit >= 5:
            v_target = 1
        p_target = max(0, limit - v_target)

        q_filter = qs.get("q", [""])[0]
        mmdd_filter = qs.get("mmdd", [""])[0]
        loc_filter = qs.get("loc", [""])[0]
        ym_filter = qs.get("ym", [""])[0]
        fav_only = qs.get("fav", ["0"])[0] == "1"
        include_hidden = qs.get("include_hidden", ["0"])[0] == "1"
        include_non_scenic = qs.get("include_non_scenic", ["0"])[0] == "1"
        filter_ns = bool(pcfg.get("filter_non_scenic", True)) and not include_non_scenic
        collapse_b = bool(pcfg.get("collapse_bursts", True)) and qs.get("collapse_bursts", ["1"])[0] != "0"
        try:
            win_days = max(0, min(15, int(qs.get("window", [str(pcfg.get("on_this_day_window_days", 3) or 3)])[0] or 3)))
        except ValueError:
            win_days = 3
        client_id = (
            qs.get("client", [None])[0]
            or self.headers.get("X-FramePad-Client")
            or self.headers.get("X-Forwarded-For")
            or self.client_address[0]
            or "default"
        ).split(",")[0].strip()[:48] or "default"

        fav_set, hidden_set, allow_scenic, captions = _load_shared_state_maps()
        bad_set = _load_bad_media_set()
        if not include_hidden and hidden_set:
            bad_set = bad_set | hidden_set
        ns_set = _load_non_scenic_set(allow_scenic) if filter_ns else None
        ns_kws = (pcfg.get("non_scenic_keywords") or []) if filter_ns else []

        filtered_items = filter_catalog_entries(
            items,
            q=q_filter,
            mmdd=mmdd_filter,
            loc=loc_filter,
            bad_set=bad_set,
            window_days=win_days,
            ym=ym_filter,
            non_scenic_set=ns_set,
            non_scenic_keywords=ns_kws,
            fav_only_set=fav_set if fav_only else None,
            allow_scenic_set=allow_scenic,
        )
        filtered_videos = filter_catalog_entries(
            videos,
            q=q_filter,
            mmdd=mmdd_filter,
            loc=loc_filter,
            bad_set=hidden_set if not include_hidden else None,
            window_days=win_days,
            ym=ym_filter,
            fav_only_set=fav_set if fav_only else None,
        )
        if not filtered_videos:
            v_target = 0
            p_target = limit

        p_progress = ""
        if order in ("seq", "sequential"):
            sampled_p = filtered_items[:p_target]
            sampled_v = filtered_videos[:v_target]
            p_progress = f"{len(sampled_p)}/{len(filtered_items)}"
        else:
            filt_sig = f"{q_filter}|{mmdd_filter}|{loc_filter}|{ym_filter}|{'fav' if fav_only else 'all'}|{'ns0' if filter_ns else 'ns1'}|{'hid1' if include_hidden else 'hid0'}|{'cb1' if collapse_b else 'cb0'}"
            sampled_p, p_cursor, p_total = deal_shuffle_deck(filtered_items, p_target, f"{client_id}|p|{filt_sig}")
            sampled_v, _, _ = deal_shuffle_deck(filtered_videos, v_target, f"{client_id}|v|{filt_sig}")
            if p_total > 0:
                p_progress = f"{p_cursor}/{p_total}"

        normalized_p = [rel if rel.startswith("media") else "media/" + rel.lstrip("/") for rel in sampled_p]
        meta_map = _load_meta_map_by_rel(normalized_p + sampled_v)
        burst_groups: dict[str, str] = {}
        if collapse_b and len(normalized_p) > 2:
            normalized_p, burst_groups = _collapse_burst_entries(normalized_p, meta_map, fav_set)

        if use_thumb and normalized_p:
            raw_preload = pcfg.get("preload_count", 12)
            preload_n = max(0, min(30, int(12 if raw_preload is None else raw_preload)))
            if preload_n > 0:
                _WARM_EXECUTOR.submit(warm_thumbs_async, normalized_p[:preload_n], pcfg)
        if use_thumb and sampled_v:
            _WARM_EXECUTOR.submit(warm_thumbs_async, sampled_v[:4], pcfg)
            try:
                from services import video_transcoder as _vt
                for v_rel in sampled_v[:2]:
                    v_src, _ = resolve_any_media_file(v_rel, pcfg)
                    if v_src:
                        _vt.prewarm_video_async(v_src, unquote(v_rel).lstrip("/"), max_height=720, max_sec=30, mute=False)
            except Exception:
                pass

        proto, host, prefix = self._base_prefix()
        p_objs = [
            self._build_media_item(rel, False, use_thumb, proto, host, prefix, meta_map, fav_set, captions, burst_groups)
            for rel in normalized_p
        ]
        v_objs = [
            self._build_media_item(rel, True, use_thumb, proto, host, prefix, meta_map, fav_set, captions, burst_groups)
            for rel in sampled_v
        ]

        # Interleave item dicts using same ratio step
        if not v_objs:
            merged_objs = p_objs
        elif not p_objs:
            merged_objs = v_objs
        else:
            step = max(1, len(p_objs) // len(v_objs))
            merged_objs = []
            vi = 0
            for idx, po in enumerate(p_objs):
                merged_objs.append(po)
                if (idx + 1) % step == 0 and vi < len(v_objs):
                    merged_objs.append(v_objs[vi])
                    vi += 1
            while vi < len(v_objs):
                merged_objs.append(v_objs[vi])
                vi += 1

        pin = _get_active_pin(client_id)
        if pin and not pin.get("mediaUrl") and pin.get("mediaRel"):
            rn = pin["mediaRel"].lstrip("/")
            route_mid = "/thumb/" if use_thumb else "/"
            pin["mediaUrl"] = f"{proto}://{host}{prefix}{route_mid}{quote(rn, safe='/')}"

        return {
            "ok": True,
            "total_photos": len(filtered_items),
            "total_videos": len(filtered_videos),
            "deck_progress": p_progress,
            "pinned": pin,
            "items": merged_objs,
        }

    def _is_lan_ip(self, ip_s: str) -> bool:
        s = str(ip_s or "").strip()
        return s.startswith(("10.", "192.168.", "127.", "::1", "172.16.", "172.17.", "172.18.", "172.19.", "172.2", "172.30.", "172.31."))

    def _check_display_auth(self, qs: dict) -> bool:
        sec_cfg = (ensure_config().get("security") or {})
        pin = str(sec_cfg.get("display_pin") or "").strip()
        tok = str(sec_cfg.get("guest_token") or "").strip()
        if not pin and not tok:
            return True
        remote_ip = str(self.headers.get("X-Real-IP") or self.headers.get("X-Forwarded-For") or self.client_address[0]).split(",", 1)[0].strip()
        if sec_cfg.get("lan_bypass", True) and self._is_lan_ip(remote_ip):
            return True
        q_tok = (qs.get("token", [""])[0] or "").strip()
        hdr_pin = str(self.headers.get("X-FramePad-Pin") or "").strip()
        ck = str(self.headers.get("Cookie") or "")
        if tok and q_tok == tok:
            return True
        if pin and hdr_pin == pin:
            return True
        expect_ck = hashlib.sha256((pin or tok).encode("utf-8")).hexdigest()[:24]
        return f"fp_auth={expect_ck}" in ck

    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path

        if path == "/health":
            self.send_response(200)
            self.send_header("Content-Type", "text/plain; charset=utf-8")
            self.end_headers()
            self.wfile.write(b"ok\n")
            return

        items, videos, pcfg = CACHE.get_state()
        web_prefix = "/" + str(pcfg.get("web_prefix", "/framepad-photos")).strip("/")
        qs = parse_qs(parsed.query)

        if path in ("/display/display_modals.js", f"{web_prefix}/display/display_modals.js", "/display_modals.js"):
            if not os.path.isfile(DISPLAY_MODALS_JS_PATH):
                self.send_response(404); self.end_headers(); return
            with open(DISPLAY_MODALS_JS_PATH, "rb") as f:
                js_bytes = f.read()
            self.send_response(200)
            self.send_header("Content-Type", "application/javascript; charset=utf-8")
            self.send_header("Content-Length", str(len(js_bytes)))
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            self.wfile.write(js_bytes)
            return

        if path in ("/display/display_extras.js", f"{web_prefix}/display/display_extras.js", "/display_extras.js"):
            if not os.path.isfile(DISPLAY_EXTRAS_JS_PATH):
                self.send_response(404); self.end_headers(); return
            with open(DISPLAY_EXTRAS_JS_PATH, "rb") as f:
                js_bytes = f.read()
            self.send_response(200)
            self.send_header("Content-Type", "application/javascript; charset=utf-8")
            self.send_header("Content-Length", str(len(js_bytes)))
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            self.wfile.write(js_bytes)
            return

        try:
            from services import ext_router as _ext_router
            if _ext_router.handle_get(self, path, web_prefix, qs, pcfg, resolve_any_media_file):
                return
        except Exception as _ext_exc:
            if path.startswith("/display/hub/ext/") or path.startswith(f"{web_prefix}/display/hub/ext/") or path.endswith("/media/transcode"):
                self._send_json({"ok": False, "error": str(_ext_exc)}, status=500)
                return

        if path in ("/display", "/display/", "/display/index.html", f"{web_prefix}/display", f"{web_prefix}/display/", f"{web_prefix}/display/index.html"):
            if not os.path.isfile(DISPLAY_HTML_PATH):
                self.send_response(404)
                self.end_headers()
                return
            with open(DISPLAY_HTML_PATH, "rb") as f:
                html_bytes = f.read()
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(html_bytes)))
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            self.wfile.write(html_bytes)
            return

        if path in ("/lite", "/lite/", "/lite/index.html", f"{web_prefix}/lite", f"{web_prefix}/lite/", f"{web_prefix}/lite/index.html"):
            if not os.path.isfile(LITE_HTML_PATH):
                self.send_response(404)
                self.end_headers()
                return
            with open(LITE_HTML_PATH, "rb") as f:
                html_bytes = f.read()
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(html_bytes)))
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            self.wfile.write(html_bytes)
            return

        if path in (
            "/manifest.json", "/display/manifest.json", "/lite/manifest.json",
            f"{web_prefix}/manifest.json", f"{web_prefix}/display/manifest.json", f"{web_prefix}/lite/manifest.json",
        ):
            mp = os.path.join(BASE_DIR, "static", "manifest.json")
            if os.path.isfile(mp):
                raw_m = open(mp, "rb").read()
                self.send_response(200)
                self.send_header("Content-Type", "application/manifest+json; charset=utf-8")
                self.send_header("Content-Length", str(len(raw_m)))
                self.send_header("Cache-Control", "public, max-age=3600")
                self.end_headers()
                self.wfile.write(raw_m)
                return
            self.send_response(404); self.end_headers(); return

        if path in ("/sw.js", "/display/sw.js", f"{web_prefix}/sw.js", f"{web_prefix}/display/sw.js"):
            sp = os.path.join(BASE_DIR, "static", "sw.js")
            if os.path.isfile(sp):
                raw_s = open(sp, "rb").read()
                self.send_response(200)
                self.send_header("Content-Type", "application/javascript; charset=utf-8")
                self.send_header("Content-Length", str(len(raw_s)))
                self.send_header("Cache-Control", "no-cache")
                self.end_headers()
                self.wfile.write(raw_s)
                return
            self.send_response(404); self.end_headers(); return

        if path in ("/upload", "/upload/", f"{web_prefix}/upload", f"{web_prefix}/upload/"):
            up_p = os.path.join(BASE_DIR, "static", "upload.html")
            if os.path.isfile(up_p):
                raw_u = open(up_p, "rb").read()
                self.send_response(200)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Content-Length", str(len(raw_u)))
                self.send_header("Cache-Control", "no-cache")
                self.end_headers()
                self.wfile.write(raw_u)
                return

        if path in ("/eink", "/eink/", f"{web_prefix}/eink", f"{web_prefix}/eink/"):
            ek_p = os.path.join(BASE_DIR, "static", "eink.html")
            if os.path.isfile(ek_p):
                raw_e = open(ek_p, "rb").read()
                self.send_response(200)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Content-Length", str(len(raw_e)))
                self.send_header("Cache-Control", "no-cache")
                self.end_headers()
                self.wfile.write(raw_e)
                return

        if path in ("/updates/kiosk-agent", f"{web_prefix}/updates/kiosk-agent"):
            ka_p = os.path.join(BASE_DIR, "deploy", "kiosk", "kiosk_agent.py")
            if os.path.isfile(ka_p):
                import hashlib as _hl
                raw_k = open(ka_p, "rb").read()
                self.send_response(200)
                self.send_header("Content-Type", "text/x-python; charset=utf-8")
                self.send_header("X-FramePad-SHA256", _hl.sha256(raw_k).hexdigest().lower())
                self.send_header("Content-Length", str(len(raw_k)))
                self.send_header("Cache-Control", "no-store")
                self.end_headers()
                self.wfile.write(raw_k)
                return
            self.send_response(404); self.end_headers(); return

        if path in ("/display/targets", f"{web_prefix}/display/targets"):
            if not self._check_display_auth(qs):
                self._send_json({"ok": False, "error": "unauthorized"}, status=401, cache_sec=0)
                return
            targets = [{"id": "all", "label": "全屋所有屏幕", "kind": "all"}]
            rooms_seen: set[str] = set()
            devs_out: list[dict] = []
            try:
                store = _load_display_clients()
                for cid, ent in sorted(store.items()):
                    rm = str(((ent or {}).get("desired") or {}).get("room") or "").strip()
                    if rm and rm not in rooms_seen:
                        rooms_seen.add(rm)
                        targets.append({"id": f"room:{rm}", "label": f"房间 · {rm}", "kind": "room"})
                    devs_out.append({"id": cid, "label": f"{cid}" + (f" ({rm})" if rm else ""), "kind": "kiosk"})
            except Exception:
                pass
            try:
                dev_p = os.path.join(BASE_DIR, "config", "devices.json")
                if not os.path.isfile(dev_p):
                    dev_p = os.path.join(os.path.dirname(os.path.dirname(CACHE_DIR)), "config", "devices.json")
                if os.path.isfile(dev_p):
                    dm = json.load(open(dev_p, "r", encoding="utf-8")) or {}
                    raw_devs = dm.get("devices") or {}
                    dev_iter = (
                        [(k, v) for k, v in raw_devs.items() if isinstance(v, dict)]
                        if isinstance(raw_devs, dict)
                        else [(str(v.get("id") or ""), v) for v in raw_devs if isinstance(v, dict)]
                    )
                    for did, dv in dev_iter:
                        did = str(dv.get("id") or did or "").strip()
                        dname = str(dv.get("name") or did)
                        rm = str(dv.get("room") or "").strip()
                        if rm and rm not in rooms_seen:
                            rooms_seen.add(rm)
                            targets.append({"id": f"room:{rm}", "label": f"房间 · {rm}", "kind": "room"})
                        if did:
                            devs_out.append({"id": did, "label": f"{dname}" + (f" ({rm})" if rm else ""), "kind": "android"})
            except Exception:
                pass
            targets.extend(devs_out)
            self._send_json({"ok": True, "targets": targets}, cache_sec=10)
            return

        if path in ("/display/hub/qr.svg", f"{web_prefix}/display/hub/qr.svg"):
            if not self._check_display_auth(qs):
                self._send_json({"ok": False, "error": "unauthorized"}, status=401, cache_sec=0)
                return
            data_txt = (qs.get("data", [""])[0] or "").strip()[:300]
            if not data_txt:
                self._send_json({"ok": False, "error": "missing data"}, status=400, cache_sec=0)
                return
            try:
                _se = os.path.join(BASE_DIR, "site-ext")
                if os.path.isdir(_se) and _se not in sys.path:
                    sys.path.insert(0, _se)
                import qrcode
                import qrcode.image.svg
                img = qrcode.make(data_txt, image_factory=qrcode.image.svg.SvgPathImage, box_size=10, border=2)
                svg_bytes = img.to_string()
                self.send_response(200)
                self.send_header("Content-Type", "image/svg+xml; charset=utf-8")
                self.send_header("Content-Length", str(len(svg_bytes)))
                self.send_header("Cache-Control", "public, max-age=300")
                self.end_headers()
                self.wfile.write(svg_bytes)
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, status=500, cache_sec=0)
            return

        if path in (
            "/display/hub/alerts", f"{web_prefix}/display/hub/alerts",
            "/display/hub/env-advice", f"{web_prefix}/display/hub/env-advice",
            "/display/hub/energy/report", f"{web_prefix}/display/hub/energy/report",
            "/display/hub/energy/bill", f"{web_prefix}/display/hub/energy/bill",
            "/display/hub/auto-rules", f"{web_prefix}/display/hub/auto-rules",
            "/display/hub/appliance-rules", f"{web_prefix}/display/hub/appliance-rules",
            "/display/hub/rules/bundle", f"{web_prefix}/display/hub/rules/bundle",
            "/display/hub/parcels", f"{web_prefix}/display/hub/parcels",
            "/display/hub/commute", f"{web_prefix}/display/hub/commute",
            "/display/hub/entrance", f"{web_prefix}/display/hub/entrance",
            "/display/hub/health", f"{web_prefix}/display/hub/health",
            "/display/hub/smart-health", f"{web_prefix}/display/hub/smart-health",
            "/display/hub/curator", f"{web_prefix}/display/hub/curator",
            "/display/hub/curator/filter-sets", f"{web_prefix}/display/hub/curator/filter-sets",
            "/display/hub/curator/faces", f"{web_prefix}/display/hub/curator/faces",
            "/display/hub/curator/faces/crop", f"{web_prefix}/display/hub/curator/faces/crop",
            "/display/hub/curator/config", f"{web_prefix}/display/hub/curator/config",
            "/display/hub/memories", f"{web_prefix}/display/hub/memories",
            "/display/hub/memories/compare", f"{web_prefix}/display/hub/memories/compare",
            "/display/security/status", f"{web_prefix}/display/security/status",
            "/display/clients/screenshot", f"{web_prefix}/display/clients/screenshot",
        ):
            if path.endswith("/security/status"):
                sec_cfg = (ensure_config().get("security") or {})
                remote_ip = str(self.headers.get("X-Real-IP") or self.headers.get("X-Forwarded-For") or self.client_address[0]).split(",", 1)[0].strip()
                self._send_json({
                    "ok": True,
                    "pin_required": bool(str(sec_cfg.get("display_pin") or "").strip()),
                    "guest_token_required": bool(str(sec_cfg.get("guest_token") or "").strip()),
                    "lan_bypass": bool(sec_cfg.get("lan_bypass", True)),
                    "is_lan": self._is_lan_ip(remote_ip),
                    "authorized": self._check_display_auth(qs),
                }, cache_sec=0)
                return
            if not self._check_display_auth(qs):
                self._send_json({"ok": False, "error": "unauthorized"}, status=401, cache_sec=0)
                return
            if path.endswith("/clients/screenshot"):
                cid = (qs.get("client", [""])[0] or "").strip()[:48]
                shot_p = os.path.join(os.path.dirname(CACHE_DIR), "kiosk_shots", f"{re.sub(r'[^A-Za-z0-9._-]', '_', cid)}.jpg")
                if not cid or not os.path.isfile(shot_p):
                    self.send_response(404); self.end_headers(); return
                raw_img = open(shot_p, "rb").read()
                self.send_response(200)
                self.send_header("Content-Type", "image/jpeg")
                self.send_header("Content-Length", str(len(raw_img)))
                self.send_header("Cache-Control", "no-store")
                self.end_headers()
                self.wfile.write(raw_img)
                return
            from services import smart_hub as _sh, photo_ai_curator as _ac
            _sh.start_daily_backup_daemon()
            _sh.start_alert_daemon()
            _ac.start_nightly_curator_daemon()
            if path.endswith("/curator/faces/crop"):
                cid = (qs.get("id", [""])[0] or "").strip()
                crop_b = _ac.get_face_crop_bytes(cid)
                if not crop_b:
                    self.send_response(404); self.end_headers(); return
                self.send_response(200)
                self.send_header("Content-Type", "image/jpeg")
                self.send_header("Content-Length", str(len(crop_b)))
                self.send_header("Cache-Control", "public, max-age=3600")
                self.end_headers()
                self.wfile.write(crop_b)
            elif path.endswith("/curator/filter-sets"):
                self._send_json(_ac.get_filter_sets(), cache_sec=60)
            elif path.endswith("/curator/faces"):
                self._send_json(_ac.get_face_clusters(), cache_sec=10)
            elif path.endswith("/curator/config"):
                self._send_json(_ac.get_ai_hw_status(), cache_sec=0)
            elif path.endswith("/memories/compare"):
                win = int(qs.get("window", ["0"])[0] or 0)
                self._send_json(_ac.get_then_vs_now_compare(window_days=win), cache_sec=60)
            elif path.endswith("/rules/bundle"):
                self._send_json(_sh.get_shared_rules_bundle(), cache_sec=0)
            elif path.endswith("/parcels"):
                inc = qs.get("all", ["0"])[0] == "1"
                self._send_json(_sh.list_parcels(include_picked=inc), cache_sec=0)
            elif path.endswith("/commute"):
                wx = _display_hub.get_weather_full() if _display_hub else None
                self._send_json(_sh.get_commute_status(wx), cache_sec=30)
            elif path.endswith("/entrance"):
                wx = _display_hub.get_weather_full() if _display_hub else None
                self._send_json(_sh.get_entrance_summary(wx), cache_sec=15)
            elif path.endswith("/smart-health"):
                self._send_json(_sh.get_smart_health(), cache_sec=60)
            elif path.endswith("/energy/bill"):
                en = _display_hub.get_energy_summary() if _display_hub else None
                ha = _display_hub.get_haos_overview() if _display_hub else None
                self._send_json(_sh.get_utility_bill_forecast(en, ha), cache_sec=30)
            elif path.endswith("/auto-rules"):
                self._send_json({"ok": True, "rules": _sh.list_auto_rules()}, cache_sec=0)
            elif path.endswith("/curator"):
                self._send_json(_ac.get_curated_stats(), cache_sec=0)
            elif path.endswith("/memories"):
                self._send_json(_ac.get_memory_cards(), cache_sec=60)
            elif path.endswith("/appliance-rules"):
                self._send_json({"ok": True, "rules": _sh.list_appliance_rules()}, cache_sec=0)
            elif path.endswith("/energy/report"):
                en = _display_hub.get_energy_summary() if _display_hub else None
                self._send_json(_sh.get_energy_report(en), cache_sec=15)
            elif path.endswith("/env-advice"):
                wx = _display_hub.get_weather_full() if _display_hub else None
                self._send_json(_sh.evaluate_environment_advice(wx), cache_sec=30)
            elif path.endswith("/health"):
                nas = _display_hub.get_nas_details() if _display_hub else None
                self._send_json(_sh.get_library_health(nas), cache_sec=15)
            else:
                if _display_hub:
                    try:
                        _sh.run_alert_checks(
                            _display_hub.get_haos_overview(),
                            _display_hub.get_energy_summary(),
                            _display_hub.get_pve_status(),
                            _display_hub.get_nas_details(),
                            _display_hub.get_weather_full(),
                        )
                    except Exception:
                        pass
                self._send_json(_sh.list_alerts(30), cache_sec=0)
            return

        if path in ("/display/weather", f"{web_prefix}/display/weather", "/lite/weather", f"{web_prefix}/lite/weather"):
            force = qs.get("force", ["0"])[0] == "1"
            if _display_hub is not None:
                self._send_json(_display_hub.get_weather_full(force=force), cache_sec=60)
            else:
                self._send_json(_get_display_weather(force=force), cache_sec=60)
            return

        if path in ("/display/hub/floorplan-img", f"{web_prefix}/display/hub/floorplan-img"):
            if _display_hub is None:
                self.send_response(501); self.end_headers(); return
            res_img = _display_hub.get_floorplan_image_bytes()
            if not res_img:
                self.send_response(404); self.end_headers(); return
            data, ctype = res_img
            self.send_response(200)
            self.send_header("Content-Type", ctype)
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", "public, max-age=1800")
            self.end_headers()
            self.wfile.write(data)
            return

        if path in (
            "/display/hub/history", f"{web_prefix}/display/hub/history",
            "/display/hub/haos", f"{web_prefix}/display/hub/haos",
            "/display/hub/energy", f"{web_prefix}/display/hub/energy",
            "/display/hub/pve", f"{web_prefix}/display/hub/pve",
            "/display/hub/pc", f"{web_prefix}/display/hub/pc",
            "/display/hub/nas", f"{web_prefix}/display/hub/nas",
            "/display/hub/events", f"{web_prefix}/display/hub/events",
            "/display/hub/profile", f"{web_prefix}/display/hub/profile",
            "/display/hub/notes", f"{web_prefix}/display/hub/notes",
            "/display/hub/haos/logbook", f"{web_prefix}/display/hub/haos/logbook",
            "/display/hub/haos/camera", f"{web_prefix}/display/hub/haos/camera",
        ):
            if _display_hub is None:
                self._send_json({"ok": False, "error": "display_hub missing"}, status=501)
                return
            if path.endswith("/haos/camera"):
                cam_id = (qs.get("entity_id", [""])[0] or "").strip()
                res_cam = _display_hub.get_camera_snapshot(cam_id)
                if not res_cam:
                    self.send_response(404); self.end_headers(); return
                data, ctype = res_cam
                self.send_response(200)
                self.send_header("Content-Type", ctype)
                self.send_header("Content-Length", str(len(data)))
                self.send_header("Cache-Control", "no-store")
                self.end_headers()
                self.wfile.write(data)
            elif path.endswith("/notes"):
                self._send_json(_display_hub.get_family_notes(), cache_sec=0)
            elif path.endswith("/haos/logbook"):
                try:
                    lh = int(qs.get("hours", ["12"])[0] or 12)
                except ValueError:
                    lh = 12
                self._send_json(_display_hub.get_haos_logbook(lh), cache_sec=0)
            elif path.endswith("/profile"):
                cid = (qs.get("client", ["default"])[0] or "default").strip()[:48]
                self._send_json(_display_hub.get_client_profile(cid), cache_sec=30)
            elif path.endswith("/nas"):
                self._send_json(_display_hub.get_nas_details(), cache_sec=8)
            elif path.endswith("/history"):
                try:
                    hrs = int(qs.get("hours", ["24"])[0] or 24)
                except ValueError:
                    hrs = 24
                self._send_json(_display_hub.get_temp_history(hrs), cache_sec=60)
            elif path.endswith("/haos"):
                self._send_json(_display_hub.get_haos_overview(), cache_sec=0)
            elif path.endswith("/energy"):
                self._send_json(_display_hub.get_energy_summary(), cache_sec=10)
            elif path.endswith("/pve"):
                self._send_json(_display_hub.get_pve_status(), cache_sec=8)
            elif path.endswith("/pc"):
                self._send_json(_display_hub.get_pc_status(), cache_sec=0)
            elif path.endswith("/events"):
                self._send_json(_display_hub.list_events(), cache_sec=0)
            return

        if path in ("/display/devices", "/display/devices/", f"{web_prefix}/display/devices", f"{web_prefix}/display/devices/"):
            if not os.path.isfile(DISPLAY_ADMIN_HTML_PATH):
                self.send_response(404)
                self.end_headers()
                return
            with open(DISPLAY_ADMIN_HTML_PATH, "rb") as f:
                html_bytes = f.read()
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(html_bytes)))
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            self.wfile.write(html_bytes)
            return

        if path in ("/updates/latest", f"{web_prefix}/updates/latest"):
            try:
                from services import self_updater as _su
            except Exception:
                import importlib.util as _ilu
                _p = os.path.join(os.path.dirname(os.path.abspath(__file__)), "self_updater.py")
                _sp = _ilu.spec_from_file_location("fp_mirror_su", _p)
                _su = _ilu.module_from_spec(_sp)
                _sp.loader.exec_module(_su)
            proto = str(self.headers.get("X-Forwarded-Proto") or "http").split(",", 1)[0].strip() or "http"
            host = str(self.headers.get("Host") or "").strip()
            prefix = web_prefix if path.startswith(f"{web_prefix}/") else ""
            base_url = f"{proto}://{host}{prefix}" if host else prefix
            payload = _su.get_mirror_latest_payload(base_url)
            self._send_json(payload, status=200 if payload.get("ok") else 404, cache_sec=0)
            return

        if path.startswith("/updates/files/") or path.startswith(f"{web_prefix}/updates/files/"):
            try:
                from services import self_updater as _su
            except Exception:
                import importlib.util as _ilu
                _p = os.path.join(os.path.dirname(os.path.abspath(__file__)), "self_updater.py")
                _sp = _ilu.spec_from_file_location("fp_mirror_su", _p)
                _su = _ilu.module_from_spec(_sp)
                _sp.loader.exec_module(_su)
            fname = urllib.parse.unquote(path.rsplit("/updates/files/", 1)[-1])
            fp = _su.resolve_mirror_file(fname)
            if not fp:
                self._send_json({"ok": False, "error": "file not found"}, status=404, cache_sec=0)
                return
            fsize = os.path.getsize(fp)
            start = 0
            end = fsize - 1
            rng = str(self.headers.get("Range") or "").strip()
            is_partial = False
            if rng.startswith("bytes=") and fsize > 0:
                spec = rng[6:].split(",", 1)[0].strip()
                if "-" in spec:
                    s_part, e_part = spec.split("-", 1)
                    try:
                        if s_part:
                            start = int(s_part)
                            end = int(e_part) if e_part else fsize - 1
                        elif e_part:
                            start = max(0, fsize - int(e_part))
                        if start < 0 or start >= fsize or end < start:
                            self.send_response(416)
                            self.send_header("Content-Range", f"bytes */{fsize}")
                            self.end_headers()
                            return
                        end = min(end, fsize - 1)
                        is_partial = True
                    except ValueError:
                        start, end, is_partial = 0, fsize - 1, False
            ctype = "application/vnd.android.package-archive" if fname.lower().endswith(".apk") else (
                "application/zip" if fname.lower().endswith(".zip") else (
                    "text/plain; charset=utf-8" if fname.lower().endswith(".txt") else "application/octet-stream"
                )
            )
            send_len = (end - start + 1) if fsize > 0 else 0
            self.send_response(206 if is_partial else 200)
            self.send_header("Content-Type", ctype)
            self.send_header("Content-Disposition", f'attachment; filename="{os.path.basename(fp)}"')
            self.send_header("Accept-Ranges", "bytes")
            self.send_header("X-Content-Type-Options", "nosniff")
            self.send_header("Cache-Control", "no-store")
            if is_partial:
                self.send_header("Content-Range", f"bytes {start}-{end}/{fsize}")
            self.send_header("Content-Length", str(send_len))
            self.end_headers()
            with open(fp, "rb") as f:
                if start > 0:
                    f.seek(start)
                left = send_len
                while left > 0:
                    chunk = f.read(min(65536, left))
                    if not chunk:
                        break
                    self.wfile.write(chunk)
                    left -= len(chunk)
            return

        if path in ("/display/config", f"{web_prefix}/display/config", "/lite/config", f"{web_prefix}/lite/config"):
            client_id = (qs.get("client", ["default"])[0] or "default").strip()[:48]
            poll_cmds = qs.get("poll_cmds", ["0"])[0] == "1"
            store = _load_display_clients()
            entry = store.get(client_id) or {}
            cmds_out = []
            if poll_cmds and entry.get("pending_commands"):
                cmds_out = list(entry.get("pending_commands") or [])
                entry["pending_commands"] = []
                store[client_id] = entry
                _save_display_clients(store)
            view = _build_client_view(client_id, entry)
            if poll_cmds:
                view["commands_to_run"] = cmds_out
            self._send_json({"ok": True, **view}, cache_sec=0)
            return

        if path in ("/display/clients", f"{web_prefix}/display/clients"):
            if not self._check_display_auth(qs):
                self._send_json({"ok": False, "error": "unauthorized"}, status=401, cache_sec=0)
                return
            store = _load_display_clients()
            clients_out = [_build_client_view(cid, ent) for cid, ent in sorted(store.items())]
            self._send_json({"ok": True, "clients": clients_out}, cache_sec=0)
            return

        if path in ("/display/status", f"{web_prefix}/display/status"):
            meta_obj = {}
            if os.path.isfile(META_PATH):
                try:
                    with open(META_PATH, "r", encoding="utf-8") as f:
                        meta_obj = json.load(f) or {}
                except Exception:
                    meta_obj = {}
            last_scan_at = int(meta_obj.get("last_scan_at") or 0)
            last_scan_str = (
                datetime.datetime.fromtimestamp(last_scan_at).strftime("%Y-%m-%d %H:%M")
                if last_scan_at > 0 else ""
            )
            nas_nodes: list[dict] = []
            try:
                cfg_all = ensure_config()
                snmp_port = int((cfg_all.get("snmp") or {}).get("listen_port", 61208) or 61208)
                enabled_nodes = [n for n in ((cfg_all.get("snmp") or {}).get("nodes") or []) if isinstance(n, dict) and n.get("enabled")]
                if enabled_nodes:
                    req = urllib.request.Request(f"http://127.0.0.1:{snmp_port}/api/4/summary", headers={"Accept": "application/json"})
                    with urllib.request.urlopen(req, timeout=2.0) as resp:
                        raw_nas = json.loads(resp.read().decode("utf-8"))
                    if isinstance(raw_nas, dict) and isinstance(raw_nas.get("nodes"), list):
                        for n in raw_nas["nodes"][:8]:
                            if not isinstance(n, dict):
                                continue
                            nas_nodes.append({
                                "name": str(n.get("name") or "NAS"),
                                "online": bool(n.get("ok", False)),
                                "cpu_pct": n.get("cpu"),
                                "mem_pct": n.get("mem"),
                                "temp_c": None,
                            })
            except Exception:
                nas_nodes = []
            self._send_json({
                "ok": True,
                "total_photos": len(items),
                "total_videos": len(videos),
                "last_scan_at": last_scan_at,
                "last_scan_str": last_scan_str,
                "nas": {"nodes": nas_nodes},
            }, cache_sec=5)
            return

        thumb_rel = None
        if path.startswith("/thumb/"):
            thumb_rel = path[len("/thumb/"):]
        elif path.startswith(f"{web_prefix}/thumb/"):
            thumb_rel = path[len(f"{web_prefix}/thumb/"):]

        if thumb_rel is not None:
            if not self._check_display_auth(qs):
                self._send_json({"ok": False, "error": "unauthorized"}, status=401, cache_sec=0)
                return
            try:
                req_w = int((qs.get("w", ["0"])[0] or "0"))
            except ValueError:
                req_w = 0
            accept_hdr = str(self.headers.get("Accept") or "").lower()
            prefer_webp = ("image/webp" in accept_hdr) or (qs.get("fmt", [""])[0].lower() == "webp")
            res = get_or_build_thumb(thumb_rel, pcfg, req_w=req_w if req_w > 0 else None, prefer_webp=prefer_webp)
            if res is None:
                self.send_response(404)
                self.end_headers()
                return
            data, ctype = res
            max_age = max(0, int(pcfg.get("cache_max_age_sec", 604800) or 0))
            self.send_response(200)
            self.send_header("Content-Type", ctype)
            self.send_header("Vary", "Accept")
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", f"public, max-age={max_age}" if max_age > 0 else "no-cache")
            self.end_headers()
            self.wfile.write(data)
            return

        if path in ("/meta", f"{web_prefix}/meta"):
            target = (qs.get("url") or qs.get("path") or [""])[0]
            meta = extract_media_metadata(target, pcfg) if target else None
            if meta is not None and target:
                rn = _normalized_rel_from_input(target, pcfg)
                favs, _, _, caps = _load_shared_state_maps()
                meta = {**meta, "isFavorite": rn in favs, "caption": caps.get(rn, "")}
            self._send_json(meta or {}, status=200 if meta else 404, cache_sec=300 if meta else 0)
            return

        if path in ("/cities", f"{web_prefix}/cities"):
            cities = list_cached_cities()
            self._send_json({"ok": True, "cities": cities})
            return

        if path in ("/stories", f"{web_prefix}/stories"):
            stories, buckets = _build_stories_and_timeline(items, pcfg)
            proto, host, prefix = self._base_prefix()
            for st in stories:
                cr = st.get("coverRel") or ""
                if cr:
                    rn = cr if cr.startswith("media") else "media/" + cr.lstrip("/")
                    st["coverUrl"] = f"{proto}://{host}{prefix}/thumb/{quote(rn, safe='/')}"
                else:
                    st["coverUrl"] = ""
            self._send_json({"ok": True, "stories": stories, "buckets": buckets[:48]})
            return

        if path in ("/timeline", f"{web_prefix}/timeline"):
            ym_q = qs.get("ym", [""])[0]
            loc_q = qs.get("loc", [""])[0]
            q_q = qs.get("q", [""])[0]
            fav_q = qs.get("fav", ["0"])[0] == "1"
            try:
                offset = max(0, int(qs.get("offset", ["0"])[0] or 0))
            except ValueError:
                offset = 0
            try:
                lim = max(1, min(120, int(qs.get("limit", ["60"])[0] or 60)))
            except ValueError:
                lim = 60
            fav_set, hidden_set, allow_scenic, captions = _load_shared_state_maps()
            ns_set = _load_non_scenic_set(allow_scenic) if bool(pcfg.get("filter_non_scenic", True)) else None
            ns_kws = (pcfg.get("non_scenic_keywords") or []) if ns_set is not None else []
            filtered = filter_catalog_entries(
                items,
                q=q_q,
                loc=loc_q,
                ym=ym_q,
                bad_set=_load_bad_media_set() | hidden_set,
                non_scenic_set=ns_set,
                non_scenic_keywords=ns_kws,
                fav_only_set=fav_set if fav_q else None,
                allow_scenic_set=allow_scenic,
            )
            page_rels = filtered[offset:offset + lim]
            norm_page = [rel if rel.startswith("media") else "media/" + rel.lstrip("/") for rel in page_rels]
            meta_map = _load_meta_map_by_rel(norm_page)
            proto, host, prefix = self._base_prefix()
            objs = [
                self._build_media_item(rel, False, True, proto, host, prefix, meta_map, fav_set, captions, {})
                for rel in norm_page
            ]
            _, buckets = _build_stories_and_timeline(items, pcfg)
            self._send_json({"ok": True, "total": len(filtered), "offset": offset, "buckets": buckets[:48], "items": objs})
            return

        if path in ("/state", f"{web_prefix}/state"):
            client_id = (qs.get("client", [None])[0] or self.headers.get("X-FramePad-Client") or "default")[:48]
            fav_set, hidden_set, allow_scenic, captions = _load_shared_state_maps()
            flagged = []
            with _GEO_LOCK:
                try:
                    with closing(_geo_db()) as conn:
                        rows = conn.execute(
                            "SELECT rel_path, non_scenic_reason FROM file_meta_cache WHERE non_scenic = 1 AND rel_path != '' ORDER BY updated_at DESC LIMIT 400"
                        ).fetchall()
                        for rp, rsn in rows:
                            if rp not in allow_scenic:
                                flagged.append({"rel": rp, "reason": rsn or "非摄影图"})
                                if len(flagged) >= 80:
                                    break
                except Exception:
                    pass
            proto, host, prefix = self._base_prefix()
            def _to_url(rn: str) -> str:
                r = rn if (rn.startswith("media") or rn.startswith("video")) else "media/" + rn.lstrip("/")
                return f"{proto}://{host}{prefix}/thumb/{quote(r, safe='/')}"
            pin = _get_active_pin(client_id)
            if pin and not pin.get("mediaUrl") and pin.get("mediaRel"):
                use_t = bool(pcfg.get("thumb_enabled", True))
                rn = pin["mediaRel"].lstrip("/")
                pin["mediaUrl"] = f"{proto}://{host}{prefix}{'/thumb/' if use_t else '/'}{quote(rn, safe='/')}"
            self._send_json({
                "ok": True,
                "favorites": sorted(fav_set),
                "favoriteUrls": [_to_url(r) for r in sorted(fav_set)],
                "hidden": sorted(hidden_set),
                "hiddenUrls": [_to_url(r) for r in sorted(hidden_set)],
                "captions": captions,
                "flaggedNonScenic": [{**f, "thumbUrl": _to_url(f["rel"])} for f in flagged],
                "pinned": pin,
            })
            return

        if path in ("/bgm", f"{web_prefix}/bgm"):
            tracks = _list_bgm_tracks(pcfg)
            proto, host, prefix = self._base_prefix()
            out_tracks = [{"name": t["name"], "url": f"{proto}://{host}{prefix}/bgm/{t['rel']}"} for t in tracks]
            self._send_json({"ok": True, "tracks": out_tracks})
            return

        bgm_rel = None
        if path.startswith("/bgm/"):
            bgm_rel = path[len("/bgm/"):]
        elif path.startswith(f"{web_prefix}/bgm/"):
            bgm_rel = path[len(f"{web_prefix}/bgm/"):]
        if bgm_rel is not None:
            tracks = _list_bgm_tracks(pcfg)
            norm_req = unquote(bgm_rel).lstrip("/")
            matched = next((t for t in tracks if t["rel"] == bgm_rel or unquote(t["rel"]).lstrip("/") == norm_req), None)
            if not matched or not os.path.isfile(matched["path"]):
                self.send_response(404)
                self.end_headers()
                return
            ctype, _ = mimetypes.guess_type(matched["path"])
            with open(matched["path"], "rb") as f:
                data = f.read()
            self._send_range_bytes(data, ctype or "audio/mpeg", "public, max-age=86400")
            return

        motion_rel = None
        if path.startswith("/motion/"):
            motion_rel = path[len("/motion/"):]
        elif path.startswith(f"{web_prefix}/motion/"):
            motion_rel = path[len(f"{web_prefix}/motion/"):]

        if motion_rel is not None:
            mp4_bytes = extract_motion_photo_bytes(motion_rel, pcfg)
            if mp4_bytes is None:
                self.send_response(404)
                self.end_headers()
                return
            if qs.get("tx", ["0"])[0] == "1":
                try:
                    import tempfile
                    from services import video_transcoder as _vt
                    with tempfile.NamedTemporaryFile(suffix=".mp4", delete=False) as tf:
                        tf.write(mp4_bytes)
                        tmp_mp4 = tf.name
                    try:
                        out_tx, _ = _vt.transcode_video_cached(tmp_mp4, f"motion:{unquote(motion_rel)}", max_height=720, max_sec=8, mute=True)
                        if out_tx and os.path.isfile(out_tx):
                            with open(out_tx, "rb") as xf:
                                mp4_bytes = xf.read()
                    finally:
                        if os.path.exists(tmp_mp4):
                            os.remove(tmp_mp4)
                except Exception:
                    pass
            self._send_range_bytes(mp4_bytes, "video/mp4", "public, max-age=604800")
            return

        if path in ("/feed", f"{web_prefix}/feed"):
            if not self._check_display_auth(qs):
                self._send_json({"ok": False, "error": "unauthorized"}, status=401, cache_sec=0)
                return
            feed_obj = self._sample_feed(items, videos, pcfg, qs)
            self._send_json(feed_obj)
            return

        if path not in ("/", "/photos.txt"):
            self.send_response(404)
            self.end_headers()
            return

        feed_obj = self._sample_feed(items, videos, pcfg, qs)
        merged = [it["url"] for it in feed_obj.get("items", [])]
        body = "".join(u + "\n" for u in merged).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("X-FramePad-Total-Photos", str(feed_obj.get("total_photos", 0)))
        self.send_header("X-FramePad-Total-Videos", str(feed_obj.get("total_videos", 0)))
        if feed_obj.get("deck_progress"):
            self.send_header("X-FramePad-Deck-Progress", feed_obj["deck_progress"])
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path
        qs = parse_qs(parsed.query)
        _, _, pcfg = CACHE.get_state()
        web_prefix = "/" + str(pcfg.get("web_prefix", "/framepad-photos")).strip("/")

        # Enforce optional PIN/token auth on all POST endpoints except /display/security/verify
        if not path.endswith("/security/verify") and not self._check_display_auth(qs):
            self._send_json({"ok": False, "error": "unauthorized"}, status=401, cache_sec=0)
            return

        try:
            from services import ext_router as _ext_router
            if _ext_router.handle_post(self, path, web_prefix, pcfg, resolve_any_media_file):
                return
        except Exception as _ext_exc:
            if "/display/hub/ext/" in path:
                self._send_json({"ok": False, "error": str(_ext_exc)}, status=500)
                return

        if path in (
            "/display/hub/haos/call", f"{web_prefix}/display/hub/haos/call",
            "/display/hub/haos/assist", f"{web_prefix}/display/hub/haos/assist",
            "/display/hub/haos/speak", f"{web_prefix}/display/hub/haos/speak",
            "/display/hub/pc/cmd", f"{web_prefix}/display/hub/pc/cmd",
            "/display/hub/pc/wol", f"{web_prefix}/display/hub/pc/wol",
            "/display/hub/energy/topology", f"{web_prefix}/display/hub/energy/topology",
            "/display/hub/events", f"{web_prefix}/display/hub/events",
            "/display/hub/events/delete", f"{web_prefix}/display/hub/events/delete",
        ):
            if _display_hub is None:
                self._send_json({"ok": False, "error": "display_hub missing"}, status=501)
                return
            try:
                body = self._read_json(max_bytes=64 * 1024)
                if path.endswith("/haos/call"):
                    self._send_json(_display_hub.call_haos_service(
                        body.get("domain", ""),
                        body.get("service", ""),
                        body.get("entity_id", ""),
                        body.get("data") or {},
                    ))
                elif path.endswith("/haos/assist"):
                    self._send_json(_display_hub.haos_assist(body.get("text", "")))
                elif path.endswith("/haos/speak"):
                    self._send_json(_display_hub.haos_speak(body.get("entity_id", ""), body.get("text", "")))
                elif path.endswith("/pc/wol"):
                    self._send_json(_display_hub.send_pc_wol())
                elif path.endswith("/energy/topology"):
                    self._send_json(_display_hub.save_power_topology(body))
                elif path.endswith("/pc/cmd"):
                    self._send_json(_display_hub.send_pc_command(body.get("cmd", ""), body.get("value")))
                elif path.endswith("/events/delete"):
                    self._send_json(_display_hub.delete_event(body.get("id", "")))
                else:
                    self._send_json(_display_hub.save_event(body))
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, status=400)
            return

        if path in ("/display/report", f"{web_prefix}/display/report"):
            try:
                body = self._read_json(max_bytes=256 * 1024)
                cid = str(body.get("client") or "").strip()[:48]
                if not cid:
                    self._send_json({"ok": False, "error": "missing client"}, status=400)
                    return
                store = _load_display_clients()
                entry = store.get(cid) or {}
                old_rep = entry.get("reported") or {}
                new_edid = str(body.get("edid_native") or "")[:32]
                new_modes = (body.get("modes") or [])[:40]
                old_modes = old_rep.get("modes") or []
                rep = {
                    "edid_native": new_edid or str(old_rep.get("edid_native") or ""),
                    "physical_mm": str(body.get("physical_mm") or "")[:32] or str(old_rep.get("physical_mm") or ""),
                    "panel_ratio": str(body.get("panel_ratio") or "")[:16] or str(old_rep.get("panel_ratio") or ""),
                    "current_mode": str(body.get("current_mode") or "")[:32],
                    "current_rate": body.get("current_rate"),
                    "hdmi_clock_mhz": body.get("hdmi_clock_mhz"),
                    "vid_clock_mhz": body.get("vid_clock_mhz"),
                    "pll_locked": body.get("pll_locked"),
                    "soc": str(body.get("soc") or "")[:64],
                    "arch": str(body.get("arch") or "")[:32],
                    "kernel": str(body.get("kernel") or "")[:64],
                    "mem_used_mb": body.get("mem_used_mb"),
                    "mem_total_mb": body.get("mem_total_mb"),
                    "temp_c": body.get("temp_c"),
                    "agent_version": str(body.get("agent_version") or old_rep.get("agent_version") or "")[:24],
                    "modes": new_modes if (new_edid and new_modes) else (old_modes or new_modes),
                }
                entry["reported"] = rep
                entry["updated_at"] = int(time.time())
                store[cid] = entry
                _save_display_clients(store)
                self._send_json({"ok": True, **_build_client_view(cid, entry)})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, status=400)
            return

        if path in ("/display/clients/apply", f"{web_prefix}/display/clients/apply"):
            try:
                body = self._read_json(max_bytes=64 * 1024)
                cid = str(body.get("client") or "").strip()[:48]
                if not cid:
                    self._send_json({"ok": False, "error": "missing client"}, status=400)
                    return
                store = _load_display_clients()
                entry = store.get(cid) or {}
                desired = dict(entry.get("desired") or {})
                for k in ("resolution", "rate", "mode", "auto_correct", "use_gpu", "fit", "interval", "dual", "night", "panel_override", "scene_preset", "room", "screen_schedule"):
                    if k in body and body[k] is not None:
                        desired[k] = body[k]
                # Apply room scene preset convenience defaults
                sp = str(body.get("scene_preset") or "").strip().lower()
                if sp == "entrance":
                    desired.update({"mode": "lite", "fit": "contain", "dual": True, "interval": 20})
                elif sp == "living":
                    desired.update({"mode": "full", "fit": "contain", "dual": True, "interval": 18})
                elif sp == "kids":
                    desired.update({"mode": "lite", "fit": "cover", "dual": False, "interval": 12})
                desired["version"] = int(desired.get("version") or 1) + 1
                entry["desired"] = desired
                store[cid] = entry
                _save_display_clients(store)
                self._send_json({"ok": True, **_build_client_view(cid, entry)})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, status=400)
            return

        if path in (
            "/display/clients/command", f"{web_prefix}/display/clients/command",
            "/display/clients/screenshot", f"{web_prefix}/display/clients/screenshot",
            "/display/hub/alerts/dismiss", f"{web_prefix}/display/hub/alerts/dismiss",
            "/display/hub/doorbell/trigger", f"{web_prefix}/display/hub/doorbell/trigger",
            "/display/hub/energy/backfill", f"{web_prefix}/display/hub/energy/backfill",
            "/display/hub/backup/run", f"{web_prefix}/display/hub/backup/run",
            "/display/hub/backup/offsite", f"{web_prefix}/display/hub/backup/offsite",
            "/display/hub/auto-rules", f"{web_prefix}/display/hub/auto-rules",
            "/display/hub/auto-rules/delete", f"{web_prefix}/display/hub/auto-rules/delete",
            "/display/hub/rules/sync", f"{web_prefix}/display/hub/rules/sync",
            "/display/hub/parcels", f"{web_prefix}/display/hub/parcels",
            "/display/hub/parcels/pick", f"{web_prefix}/display/hub/parcels/pick",
            "/display/hub/parcels/delete", f"{web_prefix}/display/hub/parcels/delete",
            "/display/hub/appliance-rules", f"{web_prefix}/display/hub/appliance-rules",
            "/display/hub/appliance-rules/delete", f"{web_prefix}/display/hub/appliance-rules/delete",
            "/display/hub/curator/scan", f"{web_prefix}/display/hub/curator/scan",
            "/display/hub/curator/faces/scan", f"{web_prefix}/display/hub/curator/faces/scan",
            "/display/hub/curator/faces/rename", f"{web_prefix}/display/hub/curator/faces/rename",
            "/display/hub/curator/faces/reset", f"{web_prefix}/display/hub/curator/faces/reset",
            "/display/hub/curator/config", f"{web_prefix}/display/hub/curator/config",
            "/display/security/verify", f"{web_prefix}/display/security/verify",
        ):
            try:
                body = self._read_json(max_bytes=2 * 1024 * 1024)
                if path.endswith("/clients/command"):
                    cid = str(body.get("client") or "").strip()[:48]
                    cmd = str(body.get("cmd") or "").strip()[:40]
                    allowed = ("restart_kiosk", "reboot_device", "screen_on", "screen_off", "capture_screenshot", "reload_browser", "update_agent")
                    if not cid or cmd not in allowed:
                        self._send_json({"ok": False, "error": "invalid client or cmd"}, status=400)
                        return
                    store = _load_display_clients()
                    entry = store.get(cid) or {}
                    q = list(entry.get("pending_commands") or [])[-9:]
                    q.append({"id": str(int(time.time() * 1000)), "cmd": cmd, "at": int(time.time())})
                    entry["pending_commands"] = q
                    store[cid] = entry
                    _save_display_clients(store)
                    self._send_json({"ok": True, "queued": cmd, "count": len(q)})
                    return
                if path.endswith("/clients/screenshot"):
                    import base64
                    cid = str(body.get("client") or "").strip()[:48]
                    b64 = str(body.get("image_base64") or "").strip()
                    if not cid or not b64:
                        self._send_json({"ok": False, "error": "missing screenshot"}, status=400)
                        return
                    raw_img = base64.b64decode(b64)
                    shot_dir = os.path.join(os.path.dirname(CACHE_DIR), "kiosk_shots")
                    os.makedirs(shot_dir, exist_ok=True)
                    shot_p = os.path.join(shot_dir, f"{re.sub(r'[^A-Za-z0-9._-]', '_', cid)}.jpg")
                    with open(shot_p, "wb") as f:
                        f.write(raw_img)
                    store = _load_display_clients()
                    entry = store.get(cid) or {}
                    entry["screenshot_at"] = int(time.time())
                    store[cid] = entry
                    _save_display_clients(store)
                    self._send_json({"ok": True, "size": len(raw_img)})
                    return
                if path.endswith("/security/verify"):
                    sec_cfg = (ensure_config().get("security") or {})
                    pin = str(sec_cfg.get("display_pin") or "").strip()
                    tok = str(sec_cfg.get("guest_token") or "").strip()
                    got_pin = str(body.get("pin") or "").strip()
                    got_tok = str(body.get("token") or "").strip()
                    ok = (not pin and not tok) or (pin and got_pin == pin) or (tok and got_tok == tok)
                    raw = json.dumps({"ok": bool(ok)}).encode("utf-8")
                    self.send_response(200 if ok else 403)
                    self.send_header("Content-Type", "application/json; charset=utf-8")
                    if ok and (pin or tok):
                        import hashlib as _hl
                        ck_val = _hl.sha256((pin or tok).encode("utf-8")).hexdigest()[:24]
                        self.send_header("Set-Cookie", f"fp_auth={ck_val}; Path=/; HttpOnly; SameSite=Lax; Max-Age=2592000")
                    self.send_header("Content-Length", str(len(raw)))
                    self.end_headers()
                    self.wfile.write(raw)
                    return
                from services import smart_hub as _sh, photo_ai_curator as _ac
                if path.endswith("/energy/backfill"):
                    self._send_json(_sh.backfill_energy_history_from_haos(int(body.get("days") or 14)))
                elif path.endswith("/backup/run"):
                    self._send_json(_sh.run_data_backup(keep=7))
                elif path.endswith("/backup/offsite"):
                    self._send_json(_sh.sync_backups_offsite())
                elif path.endswith("/auto-rules/delete"):
                    self._send_json(_sh.delete_auto_rule(str(body.get("id") or "")))
                elif path.endswith("/auto-rules"):
                    self._send_json(_sh.save_auto_rule(body))
                elif path.endswith("/rules/sync"):
                    self._send_json(_sh.sync_shared_rules_from_android(body))
                elif path.endswith("/parcels/pick"):
                    self._send_json(_sh.pick_parcel(str(body.get("id") or "")))
                elif path.endswith("/parcels/delete"):
                    self._send_json(_sh.delete_parcel(str(body.get("id") or "")))
                elif path.endswith("/parcels"):
                    self._send_json(_sh.save_parcel(body))
                elif path.endswith("/curator/faces/scan"):
                    started = _ac.start_face_scan_background(int(body.get("limit") or 80))
                    self._send_json({"ok": True, "started": started})
                elif path.endswith("/curator/faces/rename"):
                    self._send_json(_ac.rename_face_cluster(str(body.get("id") or ""), str(body.get("label") or "")))
                elif path.endswith("/curator/faces/reset"):
                    self._send_json(_ac.reset_face_clusters())
                elif path.endswith("/curator/config"):
                    from config.shared_config import save_config
                    cfg_all = ensure_config()
                    ai_c = dict(cfg_all.get("ai") or {})
                    for k in ("opencv_enabled", "use_hw_accel", "vaapi_transcode"):
                        if k in body:
                            ai_c[k] = bool(body[k])
                    if "sface_threshold" in body:
                        ai_c["sface_threshold"] = max(0.20, min(0.75, float(body["sface_threshold"] or 0.363)))
                    cfg_all["ai"] = ai_c
                    save_config(cfg_all)
                    self._send_json(_ac.get_ai_hw_status())
                elif path.endswith("/alerts/dismiss"):
                    self._send_json(_sh.dismiss_alert(str(body.get("id") or "all")))
                elif path.endswith("/doorbell/trigger"):
                    self._send_json(_sh.trigger_doorbell(str(body.get("camera_entity_id") or ""), str(body.get("title") or "门铃/门口动态抓拍")))
                elif path.endswith("/appliance-rules/delete"):
                    self._send_json(_sh.delete_appliance_rule(str(body.get("id") or "")))
                elif path.endswith("/appliance-rules"):
                    self._send_json(_sh.save_appliance_rule(body))
                elif path.endswith("/curator/scan"):
                    started = _ac.start_curation_background(int(body.get("limit") or 240))
                    self._send_json({"ok": True, "started": started})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, status=400)
            return

        if path in ("/state", f"{web_prefix}/state"):
            try:
                body = self._read_json()
                action = str(body.get("action") or "").strip().lower()
                raw_target = str(body.get("rel") or body.get("url") or "").strip()
                rel_norm = _normalized_rel_from_input(raw_target, pcfg) if raw_target else ""
                actor = str(body.get("client") or body.get("sender") or "tablet")[:48]
                now = time.time()

                with _GEO_LOCK:
                    with closing(_geo_db()) as conn:
                        if action == "restore_hidden":
                            conn.execute("UPDATE shared_photo_state SET is_hidden = 0, updated_at = ?", (now,))
                        elif action == "clear_pin":
                            tgt = str(body.get("target_client") or "all")[:48]
                            conn.execute("DELETE FROM pinned_frame WHERE target_client = ?", (tgt,))
                        elif action == "pin":
                            tgt = str(body.get("target_client") or "all")[:48] or "all"
                            dur_min = max(1, min(1440, int(body.get("duration_min", 10) or 10)))
                            cap = str(body.get("caption") or "").strip()[:120]
                            conn.execute(
                                "INSERT OR REPLACE INTO pinned_frame(target_client, media_rel, media_url, caption, sender, expires_at) VALUES (?, ?, ?, ?, ?, ?)",
                                (tgt, rel_norm, raw_target, cap, actor, now + dur_min * 60),
                            )
                        elif rel_norm:
                            cur = conn.execute(
                                "SELECT is_favorite, is_hidden, allow_scenic, caption FROM shared_photo_state WHERE rel_key = ?",
                                (rel_norm,),
                            ).fetchone()
                            is_fav = int(cur[0]) if cur else 0
                            is_hid = int(cur[1]) if cur else 0
                            allow_s = int(cur[2]) if cur else 0
                            cap = str(cur[3]) if cur else ""
                            if "favorite" in body:
                                is_fav = 1 if body["favorite"] else 0
                            elif action == "favorite":
                                is_fav = 1
                            elif action == "unfavorite":
                                is_fav = 0
                            if "hidden" in body:
                                is_hid = 1 if body["hidden"] else 0
                            elif action == "hide":
                                is_hid = 1
                            elif action == "unhide":
                                is_hid = 0
                            if "allow_scenic" in body:
                                allow_s = 1 if body["allow_scenic"] else 0
                            elif action == "allow_scenic":
                                allow_s = 1
                            if "caption" in body:
                                cap = str(body["caption"] or "").strip()[:160]
                            conn.execute(
                                "INSERT OR REPLACE INTO shared_photo_state(rel_key, is_favorite, is_hidden, allow_scenic, caption, updated_by, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                                (rel_norm, is_fav, is_hid, allow_s, cap, actor, now),
                            )
                        conn.commit()
                self._send_json({"ok": True})
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, status=400)
            return

        if path in ("/upload", f"{web_prefix}/upload"):
            try:
                body = self._read_json()
                b64 = str(body.get("data_base64") or "").strip()
                if "," in b64 and b64.startswith("data:"):
                    b64 = b64.split(",", 1)[1]
                if not b64:
                    self._send_json({"ok": False, "error": "empty data_base64"}, status=400)
                    return
                img_bytes = base64.b64decode(b64)
                orig_name = os.path.basename(str(body.get("filename") or f"upload_{int(time.time())}.jpg"))
                ext = os.path.splitext(orig_name)[1].lower()
                if ext not in (".jpg", ".jpeg", ".png", ".webp"):
                    ext = ".jpg"
                stem = re.sub(r"[^A-Za-z0-9_\u4e00-\u9fff-]", "_", os.path.splitext(orig_name)[0])[:48] or "photo"
                roots = [str(r).rstrip("/") for r in pcfg.get("roots", ["/media/photo"]) if str(r).strip()]
                root0 = os.path.realpath(roots[0] if roots else "/media/photo")
                raw_sub = str(pcfg.get("upload_subdir") or "家庭快传").replace("/", "").replace("\\", "").strip().lstrip(".")
                subdir = "家庭快传" if raw_sub in ("", ".", "..") or ".." in raw_sub else raw_sub
                ym_dir = datetime.datetime.now().strftime("%Y-%m")
                dst_dir = os.path.realpath(os.path.join(root0, subdir, ym_dir))
                if not dst_dir.startswith(root0 + os.sep):
                    raise ValueError("非法上传子目录")
                os.makedirs(dst_dir, exist_ok=True)
                fname = f"{datetime.datetime.now().strftime('%Y%m%d_%H%M%S')}_{stem}{ext}"
                dst_path = os.path.join(dst_dir, fname)
                with open(dst_path, "wb") as f:
                    f.write(img_bytes)
                try:
                    with Image.open(dst_path) as chk_img:
                        chk_img.verify()
                except Exception as img_exc:
                    try:
                        os.remove(dst_path)
                    except OSError:
                        pass
                    raise ValueError(f"上传文件不是有效图片: {img_exc}") from img_exc

                rel_posix = os.path.relpath(dst_path, root0).replace(os.sep, "/")
                rel_entry = f"media/{quote(rel_posix, safe='/')}"
                with _GEO_LOCK:
                    with open(CATALOG_PATH, "a", encoding="utf-8") as cf:
                        cf.write(rel_entry + "\n")
                extract_media_metadata(rel_entry, pcfg)
                get_or_build_thumb(rel_entry, pcfg)

                cap = str(body.get("caption") or "").strip()[:160]
                sender = str(body.get("sender") or "手机快传")[:48]
                pin_to = str(body.get("pin_to") or "all").strip()[:48]
                dur_min = max(1, min(1440, int(body.get("duration_min", 15) or 15)))
                now = time.time()
                rn = unquote(rel_entry).lstrip("/")
                with _GEO_LOCK:
                    with closing(_geo_db()) as conn:
                        conn.execute(
                            "INSERT OR REPLACE INTO shared_photo_state(rel_key, is_favorite, is_hidden, allow_scenic, caption, updated_by, updated_at) VALUES (?, ?, 0, 1, ?, ?, ?)",
                            (rn, 1 if cap else 0, cap, sender, now),
                        )
                        if pin_to and pin_to != "none":
                            resolved_targets = [pin_to]
                            if pin_to.startswith("room:"):
                                rm_name = pin_to[5:].strip()
                                resolved_targets = []
                                try:
                                    for cid, ent in _load_display_clients().items():
                                        if str(((ent or {}).get("desired") or {}).get("room") or "").strip() == rm_name:
                                            resolved_targets.append(cid)
                                except Exception:
                                    pass
                                try:
                                    dev_p = os.path.join(BASE_DIR, "config", "devices.json")
                                    if not os.path.isfile(dev_p):
                                        dev_p = os.path.join(os.path.dirname(os.path.dirname(CACHE_DIR)), "config", "devices.json")
                                    if os.path.isfile(dev_p):
                                        dm = json.load(open(dev_p, "r", encoding="utf-8")) or {}
                                        raw_devs = dm.get("devices") or {}
                                        dev_iter = (
                                            [(k, v) for k, v in raw_devs.items() if isinstance(v, dict)]
                                            if isinstance(raw_devs, dict)
                                            else [(str(v.get("id") or ""), v) for v in raw_devs if isinstance(v, dict)]
                                        )
                                        for did, dv in dev_iter:
                                            did = str(dv.get("id") or did or "").strip()
                                            if str(dv.get("room") or "").strip() == rm_name and did:
                                                resolved_targets.append(did)
                                except Exception:
                                    pass
                                if not resolved_targets:
                                    resolved_targets = ["all"]
                            for tgt_id in resolved_targets:
                                conn.execute(
                                    "INSERT OR REPLACE INTO pinned_frame(target_client, media_rel, media_url, caption, sender, expires_at) VALUES (?, ?, '', ?, ?, ?)",
                                    (tgt_id, rn, cap or f"来自 {sender} 的快传照片", sender, now + dur_min * 60),
                                )
                        conn.commit()
                proto, host, prefix = self._base_prefix()
                self._send_json({
                    "ok": True,
                    "rel": rn,
                    "thumbUrl": f"{proto}://{host}{prefix}/thumb/{rel_entry}",
                })
            except Exception as exc:
                self._send_json({"ok": False, "error": str(exc)}, status=400)
            return

        self.send_response(404)
        self.end_headers()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--scan", action="store_true")
    parser.add_argument("--serve", action="store_true")
    parser.add_argument("--port", type=int, default=61210)
    args = parser.parse_args()

    if args.scan:
        meta = scan_catalog()
        print(json.dumps(meta, ensure_ascii=False))
    if args.serve:
        class _FastHTTPServer(ThreadingHTTPServer):
            request_queue_size = 64
            daemon_threads = True
        server = _FastHTTPServer(("127.0.0.1", args.port), PhotoIndexHandler)
        print(f"FramePad photo index server listening on 127.0.0.1:{args.port} (backlog=64)", flush=True)
        server.serve_forever()


if __name__ == "__main__":
    main()
