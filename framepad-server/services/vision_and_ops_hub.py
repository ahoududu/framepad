#!/usr/bin/env python3
"""FramePad Vision, Sync & Ops Hub:
- Doorbell / motion snapshot history timeline
- Travel footprints & automatic trip albums
- Hybrid Chinese natural-language photo search
- Energy calendar heatmap, MoM comparison & valley-power advice
- Party / multi-screen sync slideshow room
- Presence/lux-driven screen auto-sleep/wake evaluator
- PVE VM/LXC safe actions & UPS status
- Weekly health digest & offsite backup runner
"""
from __future__ import annotations

import datetime
import json
import os
import re
import shutil
import sqlite3
import subprocess
import threading
import time
import urllib.request
import uuid

from config.shared_config import CACHE_DIR, ensure_config

GEO_DB_PATH = os.path.join(CACHE_DIR, "geo_cache.db") if os.path.isfile(os.path.join(CACHE_DIR, "geo_cache.db")) else os.path.join(CACHE_DIR, "photos", "geo_cache.db")
HUB_DB_PATH = os.path.join(os.path.dirname(CACHE_DIR), "framepad_hub.db")
DOORBELL_DIR = os.path.join(os.path.dirname(CACHE_DIR), "doorbell_history")

_LOCK = threading.Lock()
_SYNC_LOCK = threading.Lock()
_SYNC_STATE: dict = {
    "enabled": False,
    "current_rel": "",
    "current_url": "",
    "caption": "",
    "paused": False,
    "updated_by": "",
    "updated_at": 0,
    "seq": 0,
}

# Built-in approximate centroids for Chinese cities (used when EXIF GPS coords are absent)
_CITY_COORDS: dict[str, tuple[float, float]] = {
    "镇江": (32.1878, 119.4258), "南京": (32.0603, 118.7969), "上海": (31.2304, 121.4737),
    "苏州": (31.2989, 120.5853), "无锡": (31.4912, 120.3119), "常州": (31.8112, 119.9741),
    "扬州": (32.3942, 119.4129), "杭州": (30.2741, 120.1551), "北京": (39.9042, 116.4074),
    "天津": (39.3434, 117.3616), "重庆": (29.5630, 106.5516), "成都": (30.5728, 104.0668),
    "西安": (34.3416, 108.9398), "广州": (23.1291, 113.2644), "深圳": (22.5431, 114.0579),
    "厦门": (24.4798, 118.0894), "青岛": (36.0671, 120.3826), "武汉": (30.5928, 114.3055),
    "长沙": (28.2282, 112.9388), "三亚": (18.2528, 109.5119), "海口": (20.0440, 110.1999),
    "昆明": (25.0389, 102.7183), "丽江": (26.8721, 100.2299), "大理": (25.6065, 100.2676),
    "桂林": (25.2736, 110.2900), "黄山": (30.1319, 118.1749), "合肥": (31.8206, 117.2272),
    "宁波": (29.8683, 121.5440), "舟山": (29.9853, 122.2072), "泉州": (24.8741, 118.6757),
    "福州": (26.0745, 119.2965), "济南": (36.6512, 117.1201), "威海": (37.5131, 122.1204),
    "烟台": (37.4638, 121.4479), "大连": (38.9140, 121.6147), "沈阳": (41.8057, 123.4315),
    "哈尔滨": (45.8038, 126.5350), "郑州": (34.7466, 113.6253), "洛阳": (34.6197, 112.4540),
    "贵阳": (26.6470, 106.6302), "兰州": (36.0611, 103.8343), "西宁": (36.6171, 101.7782),
    "拉萨": (29.6500, 91.1000), "乌鲁木齐": (43.8256, 87.6168), "珠海": (22.2710, 113.5767),
    "香港": (22.3193, 114.1694), "澳门": (22.1987, 113.5439), "台北": (25.0330, 121.5654),
    "南昌": (28.6820, 115.8579), "南宁": (22.8170, 108.3665), "太原": (37.8706, 112.5489),
    "泰州": (32.4558, 119.9231), "南通": (31.9802, 120.8943), "徐州": (34.2044, 117.2841),
    "盐城": (33.3474, 120.1636), "淮安": (33.5510, 119.1132), "连云港": (34.5967, 119.2216),
    "嘉兴": (30.7461, 120.7555), "湖州": (30.8943, 120.0868), "绍兴": (30.0303, 120.5802),
    "温州": (27.9943, 120.6994), "金华": (29.0791, 119.6474), "芜湖": (31.3529, 118.4329),
    "安庆": (30.5429, 117.0638), "宣城": (30.9407, 118.7588), "九江": (29.7051, 116.0019),
    "景德镇": (29.2688, 117.1784), "上饶": (28.4549, 117.9434),
}


def _hub_conn() -> sqlite3.Connection:
    os.makedirs(os.path.dirname(HUB_DB_PATH), exist_ok=True)
    c = sqlite3.connect(HUB_DB_PATH, timeout=10)
    c.row_factory = sqlite3.Row
    c.execute("PRAGMA journal_mode=WAL")
    c.execute(
        """CREATE TABLE IF NOT EXISTS doorbell_history (
            id TEXT PRIMARY KEY,
            title TEXT NOT NULL,
            source TEXT DEFAULT '',
            file_name TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )"""
    )
    c.commit()
    return c


# ─────────────── Doorbell / Motion Snapshot History ───────────────
def record_doorbell_snapshot(img_bytes: bytes, title: str = "门铃/门口动态抓拍", source: str = "") -> dict | None:
    if not img_bytes or len(img_bytes) < 256:
        return None
    os.makedirs(DOORBELL_DIR, exist_ok=True)
    now = int(time.time())
    sid = f"db_{time.strftime('%Y%m%d_%H%M%S')}_{uuid.uuid4().hex[:5]}"
    fname = f"{sid}.jpg"
    with open(os.path.join(DOORBELL_DIR, fname), "wb") as f:
        f.write(img_bytes)
    with _LOCK:
        c = _hub_conn()
        c.execute(
            "INSERT INTO doorbell_history (id, title, source, file_name, created_at) VALUES (?, ?, ?, ?, ?)",
            (sid, str(title or "门口动态")[:60], str(source or "")[:80], fname, now),
        )
        # Keep 7 days & max 120 snapshots
        cutoff = now - 7 * 86400
        old_rows = c.execute(
            "SELECT id, file_name FROM doorbell_history WHERE created_at < ? OR id NOT IN (SELECT id FROM doorbell_history ORDER BY created_at DESC LIMIT 120)",
            (cutoff,),
        ).fetchall()
        for r in old_rows:
            fp = os.path.join(DOORBELL_DIR, r["file_name"])
            if os.path.isfile(fp):
                try:
                    os.remove(fp)
                except OSError:
                    pass
            c.execute("DELETE FROM doorbell_history WHERE id = ?", (r["id"],))
        c.commit()
        c.close()
    return {"id": sid, "title": title, "file_name": fname, "created_at": now}


def list_doorbell_history(limit: int = 40) -> dict:
    with _LOCK:
        c = _hub_conn()
        rows = [dict(r) for r in c.execute("SELECT * FROM doorbell_history ORDER BY created_at DESC LIMIT ?", (max(1, min(120, limit)),)).fetchall()]
        c.close()
    return {"ok": True, "snapshots": rows}


def resolve_doorbell_snapshot(sid: str) -> str | None:
    s = os.path.basename(str(sid or "")).strip()
    if not s:
        return None
    with _LOCK:
        c = _hub_conn()
        row = c.execute("SELECT file_name FROM doorbell_history WHERE id = ?", (s,)).fetchone()
        c.close()
    if not row:
        return None
    fp = os.path.join(DOORBELL_DIR, row["file_name"])
    return fp if os.path.isfile(fp) else None


def delete_doorbell_snapshot(sid: str) -> dict:
    with _LOCK:
        c = _hub_conn()
        if sid == "all":
            rows = c.execute("SELECT file_name FROM doorbell_history").fetchall()
            for r in rows:
                fp = os.path.join(DOORBELL_DIR, r["file_name"])
                if os.path.isfile(fp):
                    try:
                        os.remove(fp)
                    except OSError:
                        pass
            c.execute("DELETE FROM doorbell_history")
        else:
            row = c.execute("SELECT file_name FROM doorbell_history WHERE id = ?", (str(sid or ""),)).fetchone()
            if row:
                fp = os.path.join(DOORBELL_DIR, row["file_name"])
                if os.path.isfile(fp):
                    try:
                        os.remove(fp)
                    except OSError:
                        pass
                c.execute("DELETE FROM doorbell_history WHERE id = ?", (str(sid),))
        c.commit()
        c.close()
    return {"ok": True}


# ─────────────── Travel Footprints & Auto Trip Albums ───────────────
def _extract_city(loc_name: str) -> str:
    txt = str(loc_name or "").strip()
    if not txt:
        return ""
    for city in _CITY_COORDS:
        if city in txt:
            return city
    parts = re.split(r"[·,\s/]+", txt)
    for p in parts:
        p = p.replace("市", "").replace("省", "").strip()
        if p in _CITY_COORDS:
            return p
    return parts[0].replace("市", "")[:12] if parts[0] else ""


def get_trips_and_footprints() -> dict:
    if not os.path.isfile(GEO_DB_PATH):
        return {"ok": True, "footprints": [], "trips": [], "total_geotagged": 0}

    city_stats: dict[str, dict] = {}
    records: list[dict] = []
    conn = sqlite3.connect(GEO_DB_PATH, timeout=10)
    try:
        rows = conn.execute(
            "SELECT rel_path, location_name, meta_json, ym FROM file_meta_cache WHERE rel_path IS NOT NULL AND rel_path != ''"
        ).fetchall()
    finally:
        conn.close()

    total_geo = 0
    for rel, loc, mj, ym in rows:
        if not loc:
            continue
        total_geo += 1
        city = _extract_city(loc)
        if not city:
            continue
        dt_str = ""
        try:
            m = json.loads(mj or "{}")
            dt_str = str(m.get("capturedAt") or m.get("date") or m.get("taken_at") or m.get("dt") or "")[:10]
            gps_lat = m.get("lat")
            gps_lon = m.get("lon")
        except Exception:
            m = {}
            gps_lat = gps_lon = None
        if not dt_str and ym and len(str(ym)) >= 7:
            dt_str = str(ym)[:7] + "-01"
        if not dt_str:
            mm = re.search(r"(20\d{2})[/_\-](0[1-9]|1[0-2])", str(rel))
            if mm:
                dt_str = f"{mm.group(1)}-{mm.group(2)}-01"

        fallback_lat, fallback_lon = _CITY_COORDS.get(city, (0.0, 0.0))
        cs = city_stats.setdefault(city, {
            "city": city,
            "count": 0,
            "cover": rel,
            "first_date": dt_str,
            "last_date": dt_str,
            "lat": float(gps_lat) if gps_lat is not None else fallback_lat,
            "lon": float(gps_lon) if gps_lon is not None else fallback_lon,
        })
        cs["count"] += 1
        if dt_str and (not cs["first_date"] or dt_str < cs["first_date"]):
            cs["first_date"] = dt_str
        if dt_str and (not cs["last_date"] or dt_str > cs["last_date"]):
            cs["last_date"] = dt_str
            cs["cover"] = rel
        if dt_str:
            records.append({"rel": rel, "city": city, "date": dt_str})

    # Cluster consecutive non-home or multi-photo city visits into trip albums
    records.sort(key=lambda r: r["date"])
    trips: list[dict] = []
    cur: dict | None = None
    for rec in records:
        try:
            d = datetime.date.fromisoformat(rec["date"])
        except ValueError:
            continue
        if cur and cur["city"] == rec["city"] and (d - cur["_end_d"]).days <= 3:
            cur["_end_d"] = d
            cur["end_date"] = rec["date"]
            cur["count"] += 1
            if len(cur["samples"]) < 8:
                cur["samples"].append(rec["rel"])
        else:
            if cur and cur["count"] >= 6:
                trips.append({k: v for k, v in cur.items() if not k.startswith("_")})
            cur = {
                "id": f"trip_{rec['date']}_{rec['city']}",
                "title": f"{rec['date'][:7]} · {rec['city']}",
                "city": rec["city"],
                "start_date": rec["date"],
                "end_date": rec["date"],
                "count": 1,
                "cover": rec["rel"],
                "samples": [rec["rel"]],
                "_end_d": d,
            }
    if cur and cur["count"] >= 6:
        trips.append({k: v for k, v in cur.items() if not k.startswith("_")})

    # Prefer trips with newest dates and exclude huge home-city dumps from top of trip list unless tagged
    footprints = sorted(city_stats.values(), key=lambda x: -x["count"])
    trips.sort(key=lambda x: (x["end_date"], x["count"]), reverse=True)
    return {
        "ok": True,
        "total_geotagged": total_geo,
        "footprints": footprints[:60],
        "trips": trips[:40],
    }


# ─────────────── Hybrid Chinese Natural-Language Search ───────────────
def semantic_search_photos(query: str, limit: int = 48) -> dict:
    q = str(query or "").strip()
    if not q:
        return {"ok": True, "query": "", "results": [], "hints": ["试试搜：去年 镇江", "视频", "收藏", "2024-05", "南京"]}

    tokens = [t.strip().lower() for t in re.split(r"[\s,，;；]+", q) if t.strip()]
    today = datetime.date.today()
    want_year = ""
    want_ym = ""
    want_fav = False
    want_video = False
    text_terms: list[str] = []

    for tok in tokens:
        if tok in ("今年",):
            want_year = str(today.year)
        elif tok in ("去年",):
            want_year = str(today.year - 1)
        elif tok in ("前年",):
            want_year = str(today.year - 2)
        elif re.match(r"^20\d{2}-\d{2}$", tok):
            want_ym = tok
        elif re.match(r"^20\d{2}年?$", tok):
            want_year = tok[:4]
        elif tok in ("收藏", "精选", "最爱", "favorite", "fav"):
            want_fav = True
        elif tok in ("视频", "录像", "video", "mov", "mp4"):
            want_video = True
        elif tok in ("夏天", "夏季"):
            text_terms.extend(["__SEASON_SUMMER__"])
        elif tok in ("冬天", "冬季"):
            text_terms.extend(["__SEASON_WINTER__"])
        elif tok in ("春天", "春季"):
            text_terms.extend(["__SEASON_SPRING__"])
        elif tok in ("秋天", "秋季"):
            text_terms.extend(["__SEASON_AUTUMN__"])
        else:
            text_terms.append(tok)

    fav_set: set[str] = set()
    caption_map: dict[str, str] = {}
    face_hits: set[str] = set()
    if os.path.isfile(GEO_DB_PATH):
        conn = sqlite3.connect(GEO_DB_PATH, timeout=10)
        try:
            for rk, is_f, cap in conn.execute("SELECT rel_key, is_favorite, caption FROM shared_photo_state").fetchall():
                if is_f:
                    fav_set.add(rk)
                if cap:
                    caption_map[rk] = str(cap)
        except Exception:
            pass
        finally:
            conn.close()

    # Check face cluster labels from curator DB
    if os.path.isfile(HUB_DB_PATH) and text_terms:
        try:
            hc = sqlite3.connect(HUB_DB_PATH, timeout=5)
            for lbl, members_json in hc.execute("SELECT label, rel_list_json FROM face_clusters").fetchall():
                lbl_l = str(lbl or "").lower()
                if any(t in lbl_l for t in text_terms if not t.startswith("__")):
                    try:
                        for rel in json.loads(members_json or "[]"):
                            face_hits.add(str(rel))
                    except Exception:
                        pass
            hc.close()
        except Exception:
            pass

    results: list[dict] = []
    if os.path.isfile(GEO_DB_PATH):
        conn = sqlite3.connect(GEO_DB_PATH, timeout=10)
        try:
            rows = conn.execute(
                "SELECT rel_path, location_name, ym, mmdd, non_scenic, meta_json FROM file_meta_cache WHERE rel_path IS NOT NULL AND rel_path != '' ORDER BY ym DESC"
            ).fetchall()
        finally:
            conn.close()

        for rel, loc, ym, mmdd, non_scenic, mj in rows:
            rel_s = str(rel)
            rel_l = rel_s.lower()
            loc_l = str(loc or "").lower()
            cap_l = caption_map.get(rel_s, "").lower()
            ym_s = str(ym or "")
            is_vid = rel_l.endswith((".mp4", ".mov", ".m4v", ".avi", ".mkv"))
            if want_video and not is_vid:
                continue
            if want_fav and rel_s not in fav_set:
                continue
            if want_year and not ym_s.startswith(want_year):
                continue
            if want_ym and ym_s != want_ym:
                continue

            score = 0
            reasons: list[str] = []
            if want_fav:
                score += 5; reasons.append("收藏")
            if want_video:
                score += 3; reasons.append("视频")
            if want_year:
                score += 2; reasons.append(f"{want_year}年")
            if want_ym:
                score += 3; reasons.append(want_ym)
            if rel_s in face_hits:
                score += 10; reasons.append("人物簇")

            matched_all = True
            for t in text_terms:
                if t == "__SEASON_SUMMER__":
                    if len(ym_s) >= 7 and ym_s[5:7] in ("06", "07", "08"):
                        score += 2; reasons.append("夏季")
                    else:
                        matched_all = False
                elif t == "__SEASON_WINTER__":
                    if len(ym_s) >= 7 and ym_s[5:7] in ("12", "01", "02"):
                        score += 2; reasons.append("冬季")
                    else:
                        matched_all = False
                elif t == "__SEASON_SPRING__":
                    if len(ym_s) >= 7 and ym_s[5:7] in ("03", "04", "05"):
                        score += 2; reasons.append("春季")
                    else:
                        matched_all = False
                elif t == "__SEASON_AUTUMN__":
                    if len(ym_s) >= 7 and ym_s[5:7] in ("09", "10", "11"):
                        score += 2; reasons.append("秋季")
                    else:
                        matched_all = False
                elif t in loc_l:
                    score += 6; reasons.append(f"地点:{loc}")
                elif t in str(mj or "").lower():
                    score += 5; reasons.append("EXIF/相机匹配")
                elif t in cap_l:
                    score += 8; reasons.append("配文匹配")
                elif t in rel_l:
                    score += 4; reasons.append("文件名")
                elif rel_s in face_hits:
                    pass
                else:
                    matched_all = False
            if not matched_all:
                continue
            if not non_scenic:
                score += 1
            results.append({
                "rel": rel_s,
                "location": str(loc or ""),
                "ym": ym_s,
                "is_video": is_vid,
                "is_favorite": rel_s in fav_set,
                "caption": caption_map.get(rel_s, ""),
                "score": score,
                "reasons": list(dict.fromkeys(reasons))[:4],
            })
            if len(results) >= 400:
                break

    results.sort(key=lambda x: (-x["score"], x["ym"]), reverse=False)
    return {
        "ok": True,
        "query": q,
        "engine": "hybrid-metadata-face",
        "total_matched": len(results),
        "results": results[: max(1, min(120, int(limit or 48)))],
    }


# ───────── Energy Calendar Heatmap & Valley-Power Advice ─────────
def get_energy_heatmap_and_advice() -> dict:
    if not os.path.isfile(HUB_DB_PATH):
        return {"ok": True, "heatmap": [], "hourly_avg": [], "mom": {}, "valley_advice": []}
    c = sqlite3.connect(HUB_DB_PATH, timeout=10)
    c.row_factory = sqlite3.Row
    try:
        rows = c.execute("SELECT ts, day, hour, total_power_w, sockets_json FROM energy_samples ORDER BY ts ASC").fetchall()
    finally:
        c.close()

    daily_wh: dict[str, float] = {}
    daily_peak: dict[str, float] = {}
    hour_sums: dict[int, list[float]] = {h: [] for h in range(24)}
    valley_w: list[float] = []
    peak_w: list[float] = []

    prev_ts = None
    prev_w = 0.0
    prev_day = ""
    for r in rows:
        ts = int(r["ts"])
        w = float(r["total_power_w"] or 0.0)
        day = str(r["day"])
        hr = int(r["hour"])
        hour_sums[hr].append(w)
        if hr >= 21 or hr < 8:
            valley_w.append(w)
        else:
            peak_w.append(w)
        daily_peak[day] = max(daily_peak.get(day, 0.0), w)
        if prev_ts is not None and prev_day == day:
            dt_h = (ts - prev_ts) / 3600.0
            if 0 < dt_h <= 2.0:
                daily_wh[day] = daily_wh.get(day, 0.0) + ((prev_w + w) / 2.0) * dt_h
        prev_ts, prev_w, prev_day = ts, w, day

    heatmap = [
        {"day": d, "est_kwh": round(wh / 1000.0, 2), "peak_w": round(daily_peak.get(d, 0.0), 1)}
        for d, wh in sorted(daily_wh.items())
    ]
    hourly_avg = [
        {"hour": h, "avg_w": round(sum(vs) / len(vs), 1) if vs else 0.0, "is_valley": (h >= 21 or h < 8)}
        for h, vs in sorted(hour_sums.items())
    ]
    avg_valley = round(sum(valley_w) / len(valley_w), 1) if valley_w else 0.0
    avg_peak = round(sum(peak_w) / len(peak_w), 1) if peak_w else 0.0

    advice = []
    if avg_peak > avg_valley * 1.4 and avg_peak > 400:
        advice.append(f"峰电均功 {avg_peak}W 显著高于谷电 {avg_valley}W，建议将洗衣机/烘干机/热水器错峰到 21:00 后启动。")
    best_h = min((x for x in hourly_avg if x["avg_w"] > 0), key=lambda x: x["avg_w"], default=None)
    if best_h:
        advice.append(f"全天最低负载时段为 {best_h['hour']:02d}:00（约 {best_h['avg_w']}W），适合安排高功率定时任务。")
    if not advice:
        advice.append("当前负荷峰谷分布较为均衡，继续保持 21:00-08:00 谷电利用。")

    today = datetime.date.today()
    cur_m = today.strftime("%Y-%m")
    prev_m_date = today.replace(day=1) - datetime.timedelta(days=1)
    prev_m = prev_m_date.strftime("%Y-%m")
    cur_kwh = round(sum(x["est_kwh"] for x in heatmap if x["day"].startswith(cur_m)), 2)
    prev_kwh = round(sum(x["est_kwh"] for x in heatmap if x["day"].startswith(prev_m)), 2)
    return {
        "ok": True,
        "sample_count": len(rows),
        "heatmap": heatmap[-90:],
        "hourly_avg": hourly_avg,
        "mom": {
            "current_month": cur_m,
            "current_kwh": cur_kwh,
            "prev_month": prev_m,
            "prev_kwh": prev_kwh,
            "delta_pct": round((cur_kwh - prev_kwh) * 100.0 / prev_kwh, 1) if prev_kwh > 0 else None,
        },
        "valley_advice": advice,
    }


# ─────────────── Multi-Screen Sync Slideshow Room ───────────────
def get_sync_state() -> dict:
    with _SYNC_LOCK:
        return {"ok": True, **_SYNC_STATE}


def update_sync_state(body: dict) -> dict:
    with _SYNC_LOCK:
        if "enabled" in body:
            _SYNC_STATE["enabled"] = bool(body["enabled"])
        if "paused" in body:
            _SYNC_STATE["paused"] = bool(body["paused"])
        for k in ("current_rel", "current_url", "caption", "updated_by"):
            if k in body and body[k] is not None:
                _SYNC_STATE[k] = str(body[k])[:240]
        _SYNC_STATE["updated_at"] = int(time.time())
        _SYNC_STATE["seq"] = int(_SYNC_STATE["seq"]) + 1
        return {"ok": True, **_SYNC_STATE}


# ─────────── Presence / Lux Screen Auto-Sleep/Wake ───────────
def get_presence_policy_status() -> dict:
    cfg = ensure_config()
    pol = dict(cfg.get("presence_policy") or {})
    enabled = bool(pol.get("enabled", False))
    occ_eid = str(pol.get("presence_entity_id") or "").strip()
    lux_eid = str(pol.get("lux_entity_id") or "").strip()
    idle_min = max(1, int(pol.get("idle_minutes", 15) or 15))
    should_on = True
    suggested_bri = 80
    reason = "策略未启用"
    occ_state = ""
    lux_val = None

    if enabled and (occ_eid or lux_eid):
        try:
            from services import display_hub as _dh
            ov = _dh.get_haos_overview() or {}
            smap = {s["entity_id"]: s for s in (ov.get("raw_states") or []) if isinstance(s, dict) and s.get("entity_id")}
            if occ_eid and occ_eid in smap:
                st = smap[occ_eid]
                occ_state = str(st.get("state") or "").lower()
                if occ_state in ("off", "clear", "unavailable", "not_home"):
                    should_on = False
                    reason = f"人体传感器 {occ_eid} 无人"
                else:
                    should_on = True
                    reason = f"检测到有人 ({occ_state})"
            if lux_eid and lux_eid in smap:
                try:
                    lux_val = float(smap[lux_eid].get("state"))
                    suggested_bri = 25 if lux_val < 20 else (50 if lux_val < 100 else (75 if lux_val < 300 else 100))
                except (TypeError, ValueError):
                    pass
        except Exception as exc:
            reason = f"读取传感器失败: {exc}"

    return {
        "ok": True,
        "policy": {
            "enabled": enabled,
            "presence_entity_id": occ_eid,
            "lux_entity_id": lux_eid,
            "idle_minutes": idle_min,
        },
        "screen_should_be_on": should_on,
        "suggested_brightness_pct": suggested_bri,
        "occupancy_state": occ_state,
        "lux": lux_val,
        "reason": reason,
    }


def save_presence_policy(body: dict) -> dict:
    from config.shared_config import save_config
    cfg = ensure_config()
    pol = dict(cfg.get("presence_policy") or {})
    if "enabled" in body:
        pol["enabled"] = bool(body["enabled"])
    for k in ("presence_entity_id", "lux_entity_id"):
        if k in body:
            pol[k] = str(body[k] or "").strip()[:96]
    if "idle_minutes" in body:
        pol["idle_minutes"] = max(1, min(180, int(body["idle_minutes"] or 15)))
    cfg["presence_policy"] = pol
    save_config(cfg)
    return get_presence_policy_status()


# ─────────────── PVE Safe Action & UPS Summary ───────────────
def pve_guest_action(node: str, vmid: int, kind: str, action: str, confirm: bool = False) -> dict:
    if not confirm:
        return {"ok": False, "error": "需要 confirm=true 二次确认后才允许执行"}
    kind = str(kind or "lxc").lower()
    action = str(action or "").lower()
    if kind not in ("lxc", "qemu") or action not in ("reboot", "start", "stop", "shutdown"):
        return {"ok": False, "error": "非法的类型或动作"}
    pve_cfg = ensure_config().get("pve") or {}
    base = str(pve_cfg.get("base_url") or "").rstrip("/")
    tok = str(pve_cfg.get("api_token") or "").strip()
    if not base or not tok:
        return {"ok": False, "error": "服务端尚未配置 PVE api_token，暂不支持直接下发动作"}
    import ssl
    ctx = ssl._create_unverified_context()
    url = f"{base}/api2/json/nodes/{node}/{kind}/{int(vmid)}/status/{action}"
    req = urllib.request.Request(url, data=b"", headers={"Authorization": f"PVEAPIToken={tok}"}, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=10, context=ctx) as r:
            return {"ok": 200 <= r.status < 300, "status": r.status, "body": r.read().decode("utf-8", errors="ignore")[:240]}
    except Exception as exc:
        return {"ok": False, "error": str(exc)[:200]}


def get_ups_status() -> dict:
    ups_items = []
    try:
        from services import display_hub as _dh
        ov = _dh.get_haos_overview() or {}
        for s in (ov.get("raw_states") or []):
            eid = str(s.get("entity_id") or "").lower()
            fn = str((s.get("attributes") or {}).get("friendly_name") or "").lower()
            if "ups" in eid or "ups" in fn or "不间断" in fn:
                ups_items.append({
                    "entity_id": s.get("entity_id"),
                    "name": (s.get("attributes") or {}).get("friendly_name") or s.get("entity_id"),
                    "state": s.get("state"),
                    "unit": (s.get("attributes") or {}).get("unit_of_measurement") or "",
                })
    except Exception:
        pass
    return {"ok": True, "configured": bool(ups_items), "sensors": ups_items[:20]}


# ─────────────── Weekly Digest & Real Offsite Backup ───────────────
def generate_weekly_digest(push: bool = False) -> dict:
    from services import smart_hub as _sh, family_hub as _fh, display_hub as _dh
    disk = shutil.disk_usage("/")
    disk_used_gb = round(disk.used / (1024 ** 3), 2)
    disk_total_gb = round(disk.total / (1024 ** 3), 2)
    try:
        en_now = _dh.get_energy_summary()
        ha_now = _dh.get_haos_overview()
    except Exception:
        en_now = ha_now = None
    bill = _sh.get_utility_bill_forecast(energy=en_now, haos=ha_now)
    alerts = _sh.list_alerts(limit=50, include_dismissed=True).get("alerts") or []
    week_ago = int(time.time()) - 7 * 86400
    recent_alerts = sum(1 for a in alerts if int(a.get("created_at") or 0) >= week_ago)
    rems = _fh.list_reminders().get("reminders") or []
    urgent_rems = [r["title"] for r in rems if r.get("urgent")][:5]
    kids = _fh.get_kids_dashboard()

    photo_total = 0
    if os.path.isfile(GEO_DB_PATH):
        try:
            conn = sqlite3.connect(GEO_DB_PATH, timeout=5)
            photo_total = conn.execute("SELECT COUNT(*) FROM file_meta_cache").fetchone()[0]
            conn.close()
        except Exception:
            pass

    lines = [
        f"📊 FramePad 家庭周报 ({datetime.date.today().isoformat()})",
        f"- 磁盘：{disk_used_gb} / {disk_total_gb} GB",
        f"- 照片索引：{photo_total} 张",
        f"- 本月电费预估：¥{bill.get('projected_cost', bill.get('month_cost', 0))}（{bill.get('month_kwh', 0)} kWh）",
        f"- 近 7 天告警：{recent_alerts} 条",
        f"- 宝贝积分：{json.dumps(kids.get('total_points') or {}, ensure_ascii=False)}",
    ]
    if urgent_rems:
        lines.append(f"- 临近提醒/耗材：{'、'.join(urgent_rems)}")
    text = "\n".join(lines)
    pushed = []
    if push:
        pushed = _sh.dispatch_webhooks("FramePad 家庭周报", text)
    return {"ok": True, "summary_text": text, "metrics": {"disk_used_gb": disk_used_gb, "disk_total_gb": disk_total_gb, "photo_total": photo_total, "recent_alerts": recent_alerts, "urgent_reminders": urgent_rems}, "pushed": pushed}


def run_offsite_backup_sync() -> dict:
    cfg = ensure_config()
    bk_cfg = dict(cfg.get("offsite_backup") or {})
    src_dir = os.path.join(os.path.dirname(CACHE_DIR), "backups")
    target = str(bk_cfg.get("target") or "").strip()
    if not target:
        return {"ok": False, "configured": False, "error": "未配置 offsite_backup.target（可填 NAS 挂载目录或 rclone remote:path）"}
    if not os.path.isdir(src_dir):
        return {"ok": False, "error": "本地备份目录不存在"}
    if ":" in target and not os.path.isabs(target):
        rclone = shutil.which("rclone")
        if not rclone:
            return {"ok": False, "error": "未安装 rclone，请先安装或改为本地挂载目录"}
        proc = subprocess.run([rclone, "copy", src_dir, target, "--stats-one-line"], capture_output=True, text=True, timeout=180)
        return {"ok": proc.returncode == 0, "mode": "rclone", "target": target, "detail": (proc.stdout or proc.stderr or "")[:240]}
    try:
        os.makedirs(target, exist_ok=True)
        copied = 0
        for fn in os.listdir(src_dir):
            sf = os.path.join(src_dir, fn)
            if os.path.isfile(sf):
                shutil.copy2(sf, os.path.join(target, fn))
                copied += 1
        return {"ok": True, "mode": "local_mount", "target": target, "copied": copied}
    except Exception as exc:
        return {"ok": False, "error": str(exc)[:200]}
