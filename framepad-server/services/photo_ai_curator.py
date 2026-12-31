#!/usr/bin/env python3
"""Lightweight offline photo AI curator (pure Pillow + SQLite).

Computes sharpness (edge variance), 64-bit dHash perceptual duplicate groups,
screenshot/document heuristics, and quality scores without modifying originals.
If OpenCV (cv2) is installed in the future, face_clustering_available flips True.
"""
from __future__ import annotations

import datetime
import json
import os
import sqlite3
import threading
import time

from config.shared_config import CACHE_DIR

CURATOR_DB = os.path.join(CACHE_DIR, "ai_curator.db")
CATALOG_PATH = os.path.join(CACHE_DIR, "catalog.txt")
_LOCK = threading.Lock()
_SCAN_LOCK = threading.Lock()
_SCAN_STATE = {"running": False, "processed": 0, "total": 0, "message": "未开始", "updated_at": 0}


def _has_cv2() -> bool:
    try:
        import cv2  # noqa: F401
        return True
    except Exception:
        return False


def _conn() -> sqlite3.Connection:
    os.makedirs(os.path.dirname(CURATOR_DB), exist_ok=True)
    c = sqlite3.connect(CURATOR_DB, timeout=10)
    c.row_factory = sqlite3.Row
    c.execute("PRAGMA journal_mode=WAL")
    c.execute(
        """CREATE TABLE IF NOT EXISTS scores (
            rel TEXT PRIMARY KEY,
            w INTEGER,
            h INTEGER,
            sharpness REAL,
            dhash TEXT,
            quality_score REAL,
            is_blurry INTEGER,
            is_screenshot INTEGER,
            is_duplicate INTEGER,
            ym TEXT,
            scanned_at INTEGER
        )"""
    )
    c.commit()
    return c


def _compute_dhash(img) -> str:
    gray = img.convert("L").resize((9, 8))
    px = list(gray.getdata())
    bits = 0
    for row in range(8):
        for col in range(8):
            idx = row * 9 + col
            bits = (bits << 1) | (1 if px[idx] > px[idx + 1] else 0)
    return f"{bits:016x}"


def _score_image(full_path: str, rel: str) -> dict | None:
    try:
        from PIL import Image, ImageFilter, ImageStat
    except Exception:
        return None
    try:
        with Image.open(full_path) as im:
            w, h = im.size
            im_s = im.copy()
        im_s.thumbnail((320, 320))
        gray = im_s.convert("L")
        edges = gray.filter(ImageFilter.FIND_EDGES)
        sharp = float(ImageStat.Stat(edges).stddev[0] or 0.0)
        dhash = _compute_dhash(im_s)
        ratio = max(w / max(1, h), h / max(1, w))
        low = rel.lower()
        is_ss = 1 if (
            any(k in low for k in ("screenshot", "screen_shot", "截屏", "截图", "wx_camera", "invoice"))
            or (ratio >= 2.15 and sharp > 45 and min(w, h) <= 1440)
        ) else 0
        is_blur = 1 if sharp < 11.5 else 0
        q_score = max(0.0, min(100.0, sharp * 2.1 + (12.0 if min(w, h) >= 1200 else 0.0) - (35.0 if is_ss else 0.0) - (25.0 if is_blur else 0.0)))
        ym = ""
        import re
        m = re.search(r"(20\d{2})[-_/](0[1-9]|1[0-2])", rel)
        if m:
            ym = f"{m.group(1)}-{m.group(2)}"
        return {
            "rel": rel, "w": w, "h": h, "sharpness": round(sharp, 2),
            "dhash": dhash, "quality_score": round(q_score, 1),
            "is_blurry": is_blur, "is_screenshot": is_ss, "is_duplicate": 0,
            "ym": ym, "scanned_at": int(time.time()),
        }
    except Exception:
        return None


def _run_curation(limit: int = 240) -> None:
    if not _SCAN_LOCK.acquire(blocking=False):
        return
    try:
        _SCAN_STATE.update({"running": True, "processed": 0, "message": "读取照片索引…", "updated_at": int(time.time())})
        if not os.path.isfile(CATALOG_PATH):
            _SCAN_STATE.update({"running": False, "message": "未找到 catalog.txt"})
            return
        with open(CATALOG_PATH, "r", encoding="utf-8", errors="ignore") as f:
            lines = [ln.strip() for ln in f if ln.strip()]
        with _LOCK:
            c = _conn()
            seen = {r[0] for r in c.execute("SELECT rel FROM scores").fetchall()}
            seen_hashes: dict[str, str] = {}
            for r in c.execute("SELECT dhash, rel FROM scores WHERE dhash != ''").fetchall():
                seen_hashes.setdefault(r[0], r[1])
            c.close()

        todo = []
        for ln in lines:
            rel = ln.split("|", 1)[0].strip() if "|" in ln else ln
            if rel in seen:
                continue
            low = rel.lower()
            if not low.endswith((".jpg", ".jpeg", ".png", ".webp")):
                continue
            todo.append(rel)
            if len(todo) >= limit:
                break

        _SCAN_STATE["total"] = len(todo)
        done = 0
        # Resolve root mount paths from config
        from config.shared_config import ensure_config
        roots = ((ensure_config().get("photo") or {}).get("roots") or ["/media/photo"])
        batch = []
        for rel in todo:
            fp = None
            clean = rel.lstrip("/")
            cands_rel = [clean]
            if clean.startswith("media/"):
                cands_rel.insert(0, clean[6:])
            if os.path.isabs(rel) and os.path.isfile(rel):
                fp = rel
            else:
                for rt in roots:
                    for cr in cands_rel:
                        cand = os.path.join(rt, cr)
                        if os.path.isfile(cand):
                            fp = cand
                            break
                    if fp:
                        break
            if not fp:
                continue
            rec = _score_image(fp, rel)
            if rec:
                if rec["dhash"] in seen_hashes:
                    rec["is_duplicate"] = 1
                else:
                    seen_hashes[rec["dhash"]] = rel
                batch.append(rec)
                done += 1
                if done % 20 == 0:
                    _SCAN_STATE.update({"processed": done, "message": f"已分析 {done}/{len(todo)} 张…", "updated_at": int(time.time())})

        if batch:
            with _LOCK:
                c = _conn()
                c.executemany(
                    """INSERT OR REPLACE INTO scores
                       (rel, w, h, sharpness, dhash, quality_score, is_blurry, is_screenshot, is_duplicate, ym, scanned_at)
                       VALUES (:rel, :w, :h, :sharpness, :dhash, :quality_score, :is_blurry, :is_screenshot, :is_duplicate, :ym, :scanned_at)""",
                    batch,
                )
                c.commit()
                c.close()
        _SCAN_STATE.update({"running": False, "processed": done, "message": f"本轮完成 {done} 张（支持增量续扫）", "updated_at": int(time.time())})
    except Exception as exc:
        _SCAN_STATE.update({"running": False, "message": f"扫描异常: {exc}", "updated_at": int(time.time())})
    finally:
        _SCAN_LOCK.release()


def start_curation_background(limit: int = 240) -> bool:
    if _SCAN_LOCK.locked():
        return False
    threading.Thread(target=_run_curation, kwargs={"limit": max(20, min(1500, int(limit or 240)))}, daemon=True).start()
    return True


def get_curated_stats() -> dict:
    with _LOCK:
        c = _conn()
        tot = c.execute("SELECT COUNT(*) FROM scores").fetchone()[0]
        blur = c.execute("SELECT COUNT(*) FROM scores WHERE is_blurry = 1").fetchone()[0]
        dup = c.execute("SELECT COUNT(*) FROM scores WHERE is_duplicate = 1").fetchone()[0]
        ss = c.execute("SELECT COUNT(*) FROM scores WHERE is_screenshot = 1").fetchone()[0]
        hi = c.execute("SELECT COUNT(*) FROM scores WHERE quality_score >= 60 AND is_blurry = 0 AND is_screenshot = 0 AND is_duplicate = 0").fetchone()[0]
        top_rows = c.execute(
            "SELECT rel, quality_score, sharpness, ym FROM scores WHERE is_blurry=0 AND is_screenshot=0 AND is_duplicate=0 ORDER BY quality_score DESC LIMIT 24"
        ).fetchall()
        c.close()
    return {
        "ok": True,
        "engine": "pillow-dhash-edges" + ("+cv2" if _has_cv2() else ""),
        "face_clustering_available": _has_cv2(),
        "scanned": tot,
        "highlights_count": hi,
        "blurry_count": blur,
        "duplicate_count": dup,
        "screenshot_count": ss,
        "scan_state": dict(_SCAN_STATE),
        "highlights": [dict(r) for r in top_rows],
    }


def get_memory_cards() -> dict:
    """Build dynamic daily/monthly memory summary cards for /display/ and /lite/."""
    now = datetime.date.today()
    cur_ym = now.strftime("%Y-%m")
    prev_y = now.year - 1
    with _LOCK:
        c = _conn()
        m_tot = c.execute("SELECT COUNT(*) FROM scores WHERE ym = ?", (cur_ym,)).fetchone()[0]
        m_hi = c.execute(
            "SELECT COUNT(*) FROM scores WHERE ym = ? AND quality_score >= 55 AND is_blurry=0 AND is_screenshot=0 AND is_duplicate=0",
            (cur_ym,),
        ).fetchone()[0]
        scanned = c.execute("SELECT COUNT(*) FROM scores").fetchone()[0]
        c.close()
    cards = []
    if m_tot > 0:
        cards.append({"kind": "month", "title": f"{now.month}月摄影回忆", "subtitle": f"已分析 {m_tot} 张 · 精选 {m_hi} 张"})
    cards.append({"kind": "otd", "title": f"那年今日 · {now.month}月{now.day}日", "subtitle": f"重温 {prev_y} 年及往年今天的精彩瞬间"})
    if scanned > 0:
        cards.append({"kind": "ai", "title": "AI 精选净屏", "subtitle": f"已完成 {scanned} 张清晰度与连拍去重评分"})
    return {"ok": True, "cards": cards}


def get_filter_sets(limit: int = 3000) -> dict:
    """Return lists of AI-flagged bad (blurry/duplicate/screenshot) and top highlight rels."""
    with _LOCK:
        c = _conn()
        bad = [r[0] for r in c.execute(
            "SELECT rel FROM scores WHERE is_blurry=1 OR is_duplicate=1 OR is_screenshot=1 LIMIT ?",
            (max(1, min(5000, limit)),),
        ).fetchall()]
        hi = [r[0] for r in c.execute(
            "SELECT rel FROM scores WHERE quality_score >= 60 AND is_blurry=0 AND is_duplicate=0 AND is_screenshot=0 ORDER BY quality_score DESC LIMIT ?",
            (max(1, min(5000, limit)),),
        ).fetchall()]
        c.close()
    return {"ok": True, "bad_rels": bad, "highlight_rels": hi}


_NIGHTLY_STARTED = False


def start_nightly_curator_daemon() -> None:
    """Incrementally curate 150 photos per 15 min during idle hours 02:00-06:00."""
    global _NIGHTLY_STARTED
    if _NIGHTLY_STARTED:
        return
    _NIGHTLY_STARTED = True

    def _loop() -> None:
        while True:
            try:
                hr = datetime.datetime.now().hour
                if 2 <= hr < 6 and not _SCAN_LOCK.locked():
                    _run_curation(limit=150)
            except Exception:
                pass
            time.sleep(900)

    threading.Thread(target=_loop, daemon=True, name="fp-ai-nightly").start()
