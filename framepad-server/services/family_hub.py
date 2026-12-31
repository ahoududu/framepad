#!/usr/bin/env python3
"""FramePad Family Hub: kids timetable & habit tracker, parcel SMS auto-parser,
anniversaries/birthdays/consumables countdowns, and doodle/voice sticker notes.
"""
from __future__ import annotations

import base64
import datetime
import json
import os
import re
import sqlite3
import threading
import time
import uuid

from config.shared_config import CACHE_DIR

DB_PATH = os.path.join(os.path.dirname(CACHE_DIR), "framepad_hub.db")
STICKER_DIR = os.path.join(os.path.dirname(CACHE_DIR), "family_stickers")
_LOCK = threading.Lock()


def _conn() -> sqlite3.Connection:
    os.makedirs(os.path.dirname(DB_PATH), exist_ok=True)
    c = sqlite3.connect(DB_PATH, timeout=10)
    c.row_factory = sqlite3.Row
    c.execute("PRAGMA journal_mode=WAL")
    c.execute(
        """CREATE TABLE IF NOT EXISTS kids_schedule (
            id TEXT PRIMARY KEY,
            kid TEXT NOT NULL,
            weekday INTEGER NOT NULL,
            time_slot TEXT NOT NULL,
            subject TEXT NOT NULL,
            note TEXT DEFAULT '',
            updated_at INTEGER NOT NULL
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS kids_habits (
            id TEXT PRIMARY KEY,
            kid TEXT NOT NULL,
            title TEXT NOT NULL,
            icon TEXT DEFAULT '⭐',
            points INTEGER DEFAULT 1,
            enabled INTEGER DEFAULT 1,
            updated_at INTEGER NOT NULL
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS kids_checkins (
            day TEXT NOT NULL,
            habit_id TEXT NOT NULL,
            kid TEXT NOT NULL,
            points INTEGER NOT NULL,
            checked_at INTEGER NOT NULL,
            PRIMARY KEY (day, habit_id)
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS family_reminders (
            id TEXT PRIMARY KEY,
            kind TEXT NOT NULL,
            title TEXT NOT NULL,
            due_date TEXT DEFAULT '',
            repeat_yearly INTEGER DEFAULT 0,
            is_lunar INTEGER DEFAULT 0,
            total_days INTEGER DEFAULT 0,
            life_pct REAL DEFAULT -1,
            haos_entity_id TEXT DEFAULT '',
            note TEXT DEFAULT '',
            updated_at INTEGER NOT NULL
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS family_stickers (
            id TEXT PRIMARY KEY,
            kind TEXT NOT NULL,
            sender TEXT DEFAULT '家人',
            target_client TEXT DEFAULT 'all',
            caption TEXT DEFAULT '',
            file_name TEXT NOT NULL,
            mime_type TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            expires_at INTEGER NOT NULL
        )"""
    )
    c.commit()
    return c


# ─────────────────────── Kids Timetable & Habits ───────────────────────
def _seed_kids_defaults_if_empty(c: sqlite3.Connection) -> None:
    cnt = c.execute("SELECT COUNT(*) FROM kids_habits").fetchone()[0]
    if cnt == 0:
        now = int(time.time())
        defaults = [
            ("h_brush_am", "全家宝贝", "早晚刷牙", "🪥", 1),
            ("h_read", "全家宝贝", "睡前阅读 20 分钟", "📚", 2),
            ("h_hw", "浩浩", "按时完成作业", "✏️", 3),
            ("h_sport", "糖糖", "户外运动 / 跳绳", "🤸", 2),
        ]
        for hid, kid, title, icon, pts in defaults:
            c.execute(
                "INSERT OR IGNORE INTO kids_habits (id, kid, title, icon, points, enabled, updated_at) VALUES (?, ?, ?, ?, ?, 1, ?)",
                (hid, kid, title, icon, pts, now),
            )
        c.commit()


def get_kids_dashboard(day: str = "") -> dict:
    today = day.strip() if re.match(r"^\d{4}-\d{2}-\d{2}$", str(day or "").strip()) else datetime.date.today().isoformat()
    wk = datetime.date.fromisoformat(today).isoweekday()  # 1=Mon..7=Sun
    month_prefix = today[:7]
    with _LOCK:
        c = _conn()
        _seed_kids_defaults_if_empty(c)
        sched = [dict(r) for r in c.execute("SELECT * FROM kids_schedule ORDER BY weekday, time_slot, kid").fetchall()]
        habits = [dict(r) for r in c.execute("SELECT * FROM kids_habits WHERE enabled = 1 ORDER BY kid, title").fetchall()]
        checked_rows = c.execute("SELECT habit_id, points FROM kids_checkins WHERE day = ?", (today,)).fetchall()
        checked_map = {r["habit_id"]: r["points"] for r in checked_rows}
        month_pts_rows = c.execute(
            "SELECT kid, SUM(points) AS total_pts, COUNT(*) AS count FROM kids_checkins WHERE day LIKE ? GROUP BY kid",
            (month_prefix + "%",),
        ).fetchall()
        total_pts_rows = c.execute(
            "SELECT kid, SUM(points) AS total_pts FROM kids_checkins GROUP BY kid"
        ).fetchall()
        c.close()
    for h in habits:
        h["done_today"] = h["id"] in checked_map
    return {
        "ok": True,
        "day": today,
        "weekday": wk,
        "today_schedule": [s for s in sched if int(s["weekday"]) == wk],
        "schedule": sched,
        "habits": habits,
        "month_points": {r["kid"]: {"points": int(r["total_pts"] or 0), "checkins": int(r["count"] or 0)} for r in month_pts_rows},
        "total_points": {r["kid"]: int(r["total_pts"] or 0) for r in total_pts_rows},
    }


def save_kid_schedule(body: dict) -> dict:
    sid = str(body.get("id") or "").strip()[:36] or ("ks_" + uuid.uuid4().hex[:8])
    kid = str(body.get("kid") or "宝贝").strip()[:24]
    weekday = max(1, min(7, int(body.get("weekday") or 1)))
    time_slot = str(body.get("time_slot") or "08:00").strip()[:24]
    subject = str(body.get("subject") or "").strip()[:48]
    note = str(body.get("note") or "").strip()[:120]
    if not subject:
        return {"ok": False, "error": "课程/活动名不能为空"}
    now = int(time.time())
    with _LOCK:
        c = _conn()
        c.execute(
            "INSERT OR REPLACE INTO kids_schedule (id, kid, weekday, time_slot, subject, note, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
            (sid, kid, weekday, time_slot, subject, note, now),
        )
        c.commit()
        c.close()
    return {"ok": True, "id": sid}


def delete_kid_schedule(sid: str) -> dict:
    with _LOCK:
        c = _conn()
        c.execute("DELETE FROM kids_schedule WHERE id = ?", (str(sid or ""),))
        c.commit()
        c.close()
    return {"ok": True}


def save_kid_habit(body: dict) -> dict:
    hid = str(body.get("id") or "").strip()[:36] or ("kh_" + uuid.uuid4().hex[:8])
    kid = str(body.get("kid") or "全家宝贝").strip()[:24]
    title = str(body.get("title") or "").strip()[:48]
    icon = str(body.get("icon") or "⭐").strip()[:8]
    points = max(1, min(20, int(body.get("points") or 1)))
    if not title:
        return {"ok": False, "error": "打卡项目不能为空"}
    now = int(time.time())
    with _LOCK:
        c = _conn()
        c.execute(
            "INSERT OR REPLACE INTO kids_habits (id, kid, title, icon, points, enabled, updated_at) VALUES (?, ?, ?, ?, ?, 1, ?)",
            (hid, kid, title, icon, points, now),
        )
        c.commit()
        c.close()
    return {"ok": True, "id": hid}


def delete_kid_habit(hid: str) -> dict:
    with _LOCK:
        c = _conn()
        c.execute("DELETE FROM kids_habits WHERE id = ?", (str(hid or ""),))
        c.execute("DELETE FROM kids_checkins WHERE habit_id = ?", (str(hid or ""),))
        c.commit()
        c.close()
    return {"ok": True}


def toggle_kid_checkin(habit_id: str, day: str = "") -> dict:
    today = day.strip() if re.match(r"^\d{4}-\d{2}-\d{2}$", str(day or "").strip()) else datetime.date.today().isoformat()
    hid = str(habit_id or "").strip()
    if not hid:
        return {"ok": False, "error": "missing habit_id"}
    with _LOCK:
        c = _conn()
        h = c.execute("SELECT * FROM kids_habits WHERE id = ?", (hid,)).fetchone()
        if not h:
            c.close()
            return {"ok": False, "error": "打卡项目不存在"}
        existing = c.execute("SELECT 1 FROM kids_checkins WHERE day = ? AND habit_id = ?", (today, hid)).fetchone()
        if existing:
            c.execute("DELETE FROM kids_checkins WHERE day = ? AND habit_id = ?", (today, hid))
            done = False
        else:
            c.execute(
                "INSERT INTO kids_checkins (day, habit_id, kid, points, checked_at) VALUES (?, ?, ?, ?, ?)",
                (today, hid, h["kid"], int(h["points"] or 1), int(time.time())),
            )
            done = True
        c.commit()
        c.close()
    return {"ok": True, "habit_id": hid, "day": today, "done": done}


# ─────────────────────── Parcel SMS Auto-Parser ───────────────────────
_CARRIER_PATTERNS = [
    ("菜鸟驿站", r"菜鸟(?:驿站)?"),
    ("丰巢", r"丰巢"),
    ("妈妈驿站", r"妈妈驿站"),
    ("兔喜", r"兔喜(?:生活)?"),
    ("驿收发", r"驿收发"),
    ("速递易", r"速递易"),
    ("顺丰", r"顺丰"),
    ("京东", r"京东"),
    ("中通", r"中通"),
    ("圆通", r"圆通"),
    ("韵达", r"韵达"),
    ("申通", r"申通"),
    ("极兔", r"极兔"),
    ("邮政", r"(?:中国)?邮政|EMS"),
]

_CODE_PATTERNS = [
    re.compile(r"(?:取件码|提取码|取货码|提货码|验证码|凭)[：:\s为是]*([A-Za-z0-9]{1,3}(?:-[A-Za-z0-9]{1,4}){1,3})"),
    re.compile(r"(?:取件码|提取码|取货码|提货码|取件)[：:\s为是]*([A-Za-z0-9]{4,10})"),
    re.compile(r"凭\s*([A-Za-z0-9]{4,10})\s*(?:到|至|前往|领取|取件)"),
    re.compile(r"\b(\d{1,2}-\d{1,2}-\d{3,5})\b"),
]

_STATION_PATTERNS = [
    re.compile(r"(?:已(?:到|达|存放于|暂存至?|投入|放入)|送达|前往|至|到)\s*([^，。；,;\n]{2,26}(?:驿站|快递柜|丰巢柜?|代收点|菜鸟|门店|便利店|超市|物业|门卫))"),
    re.compile(r"【([^】]{2,20})】"),
]


def parse_parcel_sms(text: str, save: bool = False) -> dict:
    raw = str(text or "").strip()
    if not raw:
        return {"ok": False, "error": "短信内容为空"}

    carrier = ""
    for label, pat in _CARRIER_PATTERNS:
        if re.search(pat, raw, re.IGNORECASE):
            carrier = label
            break

    code = ""
    for pat in _CODE_PATTERNS:
        m = pat.search(raw)
        if m:
            code = m.group(1).strip()
            break
    if not code:
        # Fallback: standalone 6-8 digit code
        m = re.search(r"(?<!\d)(\d{6,8})(?!\d)", raw)
        if m:
            code = m.group(1)

    station = ""
    for pat in _STATION_PATTERNS:
        m = pat.search(raw)
        if m:
            cand = m.group(1).strip()
            if cand and cand != carrier:
                station = cand
                break
    if not station and carrier in ("菜鸟驿站", "丰巢", "妈妈驿站", "兔喜", "驿收发", "速递易"):
        station = carrier

    if not code:
        return {"ok": False, "error": "未能从短信中识别取件码", "parsed": {"carrier": carrier, "station": station, "code": ""}}

    parsed = {
        "carrier": carrier or "快递",
        "code": code,
        "station": station,
        "note": raw[:100],
    }
    saved_item = None
    if save:
        from services import smart_hub as _sh
        saved_item = _sh.save_parcel(parsed)
    return {"ok": True, "parsed": parsed, "saved": saved_item}


# ─────────────── Anniversaries, Birthdays & Consumables ───────────────
def list_reminders() -> dict:
    today = datetime.date.today()
    with _LOCK:
        c = _conn()
        rows = [dict(r) for r in c.execute("SELECT * FROM family_reminders ORDER BY kind, due_date, title").fetchall()]
        c.close()

    # Optional live HAOS lookup for consumable percentage sensors
    ha_states: dict[str, dict] = {}
    if any(r.get("haos_entity_id") for r in rows):
        try:
            from services import display_hub as _dh
            ov = _dh.get_haos_overview() or {}
            for s in (ov.get("raw_states") or []):
                if isinstance(s, dict) and s.get("entity_id"):
                    ha_states[s["entity_id"]] = s
        except Exception:
            pass

    out = []
    for r in rows:
        days_left = None
        due_str = str(r.get("due_date") or "").strip()
        if re.match(r"^\d{4}-\d{2}-\d{2}$", due_str):
            try:
                d = datetime.date.fromisoformat(due_str)
                if r.get("repeat_yearly"):
                    cand = datetime.date(today.year, d.month, min(d.day, 28 if d.month == 2 and not (today.year % 4 == 0 and (today.year % 100 != 0 or today.year % 400 == 0)) else d.day))
                    if cand < today:
                        ny = today.year + 1
                        cand = datetime.date(ny, d.month, min(d.day, 28 if d.month == 2 and not (ny % 4 == 0 and (ny % 100 != 0 or ny % 400 == 0)) else d.day))
                    days_left = (cand - today).days
                    r["next_date"] = cand.isoformat()
                else:
                    days_left = (d - today).days
                    r["next_date"] = due_str
            except ValueError:
                pass

        # Compute consumable remaining %
        life_pct = float(r.get("life_pct") if r.get("life_pct") is not None else -1)
        eid = str(r.get("haos_entity_id") or "").strip()
        if eid and eid in ha_states:
            try:
                life_pct = max(0.0, min(100.0, float(ha_states[eid].get("state"))))
            except (TypeError, ValueError):
                pass
        elif life_pct < 0 and days_left is not None and int(r.get("total_days") or 0) > 0:
            life_pct = round(max(0.0, min(100.0, days_left * 100.0 / int(r["total_days"]))), 1)

        r["days_left"] = days_left
        r["life_pct_computed"] = round(life_pct, 1) if life_pct >= 0 else None
        r["urgent"] = (days_left is not None and days_left <= 14) or (life_pct >= 0 and life_pct <= 15)
        out.append(r)

    out.sort(key=lambda x: (0 if x.get("urgent") else 1, x.get("days_left") if x.get("days_left") is not None else 99999))
    return {"ok": True, "reminders": out}


def save_reminder(body: dict) -> dict:
    rid = str(body.get("id") or "").strip()[:36] or ("rm_" + uuid.uuid4().hex[:8])
    kind = str(body.get("kind") or "anniversary").strip().lower()
    if kind not in ("anniversary", "birthday", "document", "consumable"):
        kind = "anniversary"
    title = str(body.get("title") or "").strip()[:60]
    if not title:
        return {"ok": False, "error": "标题不能为空"}
    due_date = str(body.get("due_date") or "").strip()[:10]
    repeat_yearly = 1 if body.get("repeat_yearly") else 0
    is_lunar = 1 if body.get("is_lunar") else 0
    total_days = max(0, min(3650, int(body.get("total_days") or 0)))
    life_pct = float(body["life_pct"]) if body.get("life_pct") not in (None, "", -1) else -1.0
    haos_eid = str(body.get("haos_entity_id") or "").strip()[:96]
    note = str(body.get("note") or "").strip()[:160]
    now = int(time.time())
    with _LOCK:
        c = _conn()
        c.execute(
            """INSERT OR REPLACE INTO family_reminders
               (id, kind, title, due_date, repeat_yearly, is_lunar, total_days, life_pct, haos_entity_id, note, updated_at)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            (rid, kind, title, due_date, repeat_yearly, is_lunar, total_days, life_pct, haos_eid, note, now),
        )
        c.commit()
        c.close()
    return {"ok": True, "id": rid}


def reset_consumable(rid: str) -> dict:
    with _LOCK:
        c = _conn()
        row = c.execute("SELECT total_days FROM family_reminders WHERE id = ?", (str(rid or ""),)).fetchone()
        if not row:
            c.close()
            return {"ok": False, "error": "未找到记录"}
        td = max(1, int(row["total_days"] or 180))
        new_due = (datetime.date.today() + datetime.timedelta(days=td)).isoformat()
        c.execute("UPDATE family_reminders SET due_date = ?, life_pct = 100, updated_at = ? WHERE id = ?", (new_due, int(time.time()), str(rid)))
        c.commit()
        c.close()
    return {"ok": True, "due_date": new_due}


def delete_reminder(rid: str) -> dict:
    with _LOCK:
        c = _conn()
        c.execute("DELETE FROM family_reminders WHERE id = ?", (str(rid or ""),))
        c.commit()
        c.close()
    return {"ok": True}


# ─────────────────── Doodle & Voice Note Stickers ───────────────────
_ALLOWED_AUDIO_EXT = {
    "audio/webm": ".webm",
    "audio/ogg": ".ogg",
    "audio/mp4": ".m4a",
    "audio/aac": ".m4a",
    "audio/wav": ".wav",
    "audio/x-wav": ".wav",
    "audio/mpeg": ".mp3",
}


def _cleanup_expired_stickers(c: sqlite3.Connection) -> None:
    now = int(time.time())
    expired = c.execute("SELECT id, file_name FROM family_stickers WHERE expires_at < ?", (now,)).fetchall()
    for r in expired:
        fp = os.path.join(STICKER_DIR, r["file_name"])
        if os.path.isfile(fp):
            try:
                os.remove(fp)
            except OSError:
                pass
    if expired:
        c.execute("DELETE FROM family_stickers WHERE expires_at < ?", (now,))
        c.commit()


def save_sticker(body: dict) -> dict:
    kind = str(body.get("kind") or "").strip().lower()
    if kind not in ("doodle", "voice"):
        return {"ok": False, "error": "kind 必须是 doodle 或 voice"}
    data_url = str(body.get("data_url") or "").strip()
    if not data_url.startswith("data:") or ";base64," not in data_url:
        return {"ok": False, "error": "无效的 base64 data_url"}
    header, b64_part = data_url.split(";base64,", 1)
    mime = header[5:].split(";", 1)[0].strip().lower()
    if kind == "doodle":
        if mime != "image/png":
            return {"ok": False, "error": "涂鸦仅支持 image/png"}
        ext = ".png"
        max_len = 512 * 1024
    else:
        ext = _ALLOWED_AUDIO_EXT.get(mime, "")
        if not ext:
            return {"ok": False, "error": f"不支持的语音格式: {mime}"}
        max_len = 2 * 1024 * 1024

    try:
        raw = base64.b64decode(b64_part)
    except Exception:
        return {"ok": False, "error": "base64 解码失败"}
    if not raw or len(raw) > max_len:
        return {"ok": False, "error": f"文件大小超出限制 ({max_len // 1024} KB)"}

    os.makedirs(STICKER_DIR, exist_ok=True)
    sid = f"{kind}_{uuid.uuid4().hex[:10]}"
    fname = f"{sid}{ext}"
    with open(os.path.join(STICKER_DIR, fname), "wb") as f:
        f.write(raw)

    sender = str(body.get("sender") or "家人").strip()[:24]
    target = str(body.get("target_client") or "all").strip()[:48]
    caption = str(body.get("caption") or "").strip()[:120]
    ttl_hours = max(1, min(168, int(body.get("ttl_hours") or 24)))
    now = int(time.time())
    with _LOCK:
        c = _conn()
        _cleanup_expired_stickers(c)
        c.execute(
            """INSERT INTO family_stickers (id, kind, sender, target_client, caption, file_name, mime_type, created_at, expires_at)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            (sid, kind, sender, target, caption, fname, mime, now, now + ttl_hours * 3600),
        )
        c.commit()
        c.close()
    return {"ok": True, "id": sid, "kind": kind, "mime_type": mime, "size": len(raw)}


def list_stickers(target_client: str = "", limit: int = 20) -> dict:
    with _LOCK:
        c = _conn()
        _cleanup_expired_stickers(c)
        if target_client and target_client != "all":
            rows = c.execute(
                "SELECT * FROM family_stickers WHERE target_client IN ('all', ?) ORDER BY created_at DESC LIMIT ?",
                (target_client, max(1, min(50, limit))),
            ).fetchall()
        else:
            rows = c.execute(
                "SELECT * FROM family_stickers ORDER BY created_at DESC LIMIT ?",
                (max(1, min(50, limit)),),
            ).fetchall()
        c.close()
    return {"ok": True, "stickers": [dict(r) for r in rows]}


def resolve_sticker_file(sticker_id: str) -> tuple[str | None, str]:
    sid = os.path.basename(str(sticker_id or "")).strip()
    if not sid:
        return None, ""
    with _LOCK:
        c = _conn()
        row = c.execute("SELECT file_name, mime_type FROM family_stickers WHERE id = ?", (sid,)).fetchone()
        c.close()
    if not row:
        return None, ""
    fp = os.path.join(STICKER_DIR, row["file_name"])
    if not os.path.isfile(fp):
        return None, ""
    return fp, str(row["mime_type"])


def delete_sticker(sticker_id: str) -> dict:
    with _LOCK:
        c = _conn()
        row = c.execute("SELECT file_name FROM family_stickers WHERE id = ?", (str(sticker_id or ""),)).fetchone()
        if row:
            fp = os.path.join(STICKER_DIR, row["file_name"])
            if os.path.isfile(fp):
                try:
                    os.remove(fp)
                except OSError:
                    pass
            c.execute("DELETE FROM family_stickers WHERE id = ?", (str(sticker_id),))
            c.commit()
        c.close()
    return {"ok": True}
