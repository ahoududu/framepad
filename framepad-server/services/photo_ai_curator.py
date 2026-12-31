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
import re
import sqlite3
import sys
import threading
import time

from config.shared_config import BASE_DIR, CACHE_DIR

_SITE_EXT = os.path.join(BASE_DIR, "site-ext")
if os.path.isdir(_SITE_EXT) and _SITE_EXT not in sys.path:
    sys.path.insert(0, _SITE_EXT)

CURATOR_DB = os.path.join(CACHE_DIR, "ai_curator.db")
GEO_DB = os.path.join(CACHE_DIR, "geo_cache.db")
FACES_DIR = os.path.join(CACHE_DIR, "faces")
CATALOG_PATH = os.path.join(CACHE_DIR, "catalog.txt")
_LOCK = threading.Lock()
_SCAN_LOCK = threading.Lock()
_FACE_LOCK = threading.Lock()
_SCAN_STATE = {"running": False, "processed": 0, "total": 0, "message": "未开始", "updated_at": 0}
_FACE_STATE = {"running": False, "processed": 0, "total": 0, "faces_found": 0, "message": "未开始", "updated_at": 0}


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
    c.execute(
        """CREATE TABLE IF NOT EXISTS face_clusters (
            id TEXT PRIMARY KEY,
            label TEXT NOT NULL,
            centroid_json TEXT NOT NULL,
            cover_file TEXT DEFAULT '',
            count INTEGER DEFAULT 0,
            updated_at INTEGER NOT NULL
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS face_instances (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            rel TEXT NOT NULL,
            cluster_id TEXT NOT NULL,
            crop_file TEXT DEFAULT '',
            box_json TEXT DEFAULT '',
            sim REAL DEFAULT 0,
            scanned_at INTEGER NOT NULL,
            UNIQUE(rel, cluster_id, box_json)
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS face_scanned_files (
            rel TEXT PRIMARY KEY,
            faces_count INTEGER DEFAULT 0,
            scanned_at INTEGER NOT NULL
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


def _resolve_photo_path(rel: str, roots: list[str]) -> str | None:
    clean = rel.lstrip("/")
    from urllib.parse import unquote
    clean_uq = unquote(clean)
    cands_rel = [clean, clean_uq]
    for c_item in (clean, clean_uq):
        if c_item.startswith("media/"):
            cands_rel.insert(0, c_item[6:])
    if os.path.isabs(rel) and os.path.isfile(rel):
        return rel
    for rt in roots:
        for cr in cands_rel:
            cand = os.path.join(rt, cr)
            if os.path.isfile(cand):
                return cand
    return None


def _compute_face_embedding(cv2, np, face_bgr) -> list[float]:
    """Compute a normalized visual embedding (LBP-like gradient + resized gray + HSV chroma)."""
    resized = cv2.resize(face_bgr, (48, 48))
    gray = cv2.cvtColor(resized, cv2.COLOR_BGR2GRAY)
    eq = cv2.equalizeHist(gray)
    # 16x16 equalized luminance descriptor (captures face structure)
    g16 = cv2.resize(eq, (16, 16)).astype(np.float32).flatten()
    g16 = (g16 - g16.mean()) / (g16.std() + 1e-6)
    # Horizontal & vertical Sobel gradient energy on 4x4 grid (captures eyes/nose/mouth layout)
    gx = cv2.Sobel(eq, cv2.CV_32F, 1, 0, ksize=3)
    gy = cv2.Sobel(eq, cv2.CV_32F, 0, 1, ksize=3)
    mag = np.sqrt(gx * gx + gy * gy)
    g_feats = []
    for r in range(4):
        for col in range(4):
            patch = mag[r * 12:(r + 1) * 12, col * 12:(col + 1) * 12]
            g_feats.append(float(patch.mean()))
            g_feats.append(float(patch.std()))
    gf = np.array(g_feats, dtype=np.float32)
    gf = (gf - gf.mean()) / (gf.std() + 1e-6)
    # Lower-weight HSV hue/sat histogram (skin/hair/context hint)
    hsv = cv2.cvtColor(resized, cv2.COLOR_BGR2HSV)
    hist_h = cv2.calcHist([hsv], [0], None, [12], [0, 180]).flatten().astype(np.float32)
    hist_h = hist_h / (np.linalg.norm(hist_h) + 1e-6)
    hist_s = cv2.calcHist([hsv], [1], None, [8], [0, 256]).flatten().astype(np.float32)
    hist_s = hist_s / (np.linalg.norm(hist_s) + 1e-6)
    vec = np.concatenate([g16 * 0.65, gf * 0.55, hist_h * 0.30, hist_s * 0.25])
    vec = vec / (np.linalg.norm(vec) + 1e-6)
    return [round(float(x), 5) for x in vec.tolist()]


def _cosine_sim(a: list[float], b: list[float]) -> float:
    if not a or not b or len(a) != len(b):
        return 0.0
    dot = sum(x * y for x, y in zip(a, b))
    na = sum(x * x for x in a) ** 0.5
    nb = sum(y * y for y in b) ** 0.5
    return float(dot / (na * nb + 1e-9))


def _get_ai_cfg() -> dict:
    try:
        from config.shared_config import ensure_config
        ai = (ensure_config().get("ai") or {})
    except Exception:
        ai = {}
    return {
        "opencv_enabled": bool(ai.get("opencv_enabled", True)),
        "use_hw_accel": bool(ai.get("use_hw_accel", False)),
        "vaapi_transcode": bool(ai.get("vaapi_transcode", True)),
        "sface_threshold": max(0.20, min(0.75, float(ai.get("sface_threshold", 0.363) or 0.363))),
    }


def get_ai_hw_status() -> dict:
    import shutil
    cfg = _get_ai_cfg()
    models_dir = os.path.join(CACHE_DIR, "models")
    yunet_p = os.path.join(models_dir, "face_detection_yunet_2023mar.onnx")
    sface_p = os.path.join(models_dir, "face_recognition_sface_2021dec.onnx")
    has_cv = _has_cv2()
    have_ocl = False
    cv_ver = ""
    if has_cv:
        try:
            import cv2
            cv_ver = str(cv2.__version__)
            have_ocl = bool(cv2.ocl.haveOpenCL())
        except Exception:
            pass
    dri_render = os.path.exists("/dev/dri/renderD128")
    kfd = os.path.exists("/dev/kfd")
    ffmpeg_ok = bool(shutil.which("ffmpeg"))
    vaapi_ok = bool(dri_render and os.path.isfile("/usr/lib/x86_64-linux-gnu/dri/radeonsi_drv_video.so"))
    yunet_ok = os.path.isfile(yunet_p) and os.path.getsize(yunet_p) > 100000
    sface_ok = os.path.isfile(sface_p) and os.path.getsize(sface_p) > 10_000_000
    if not cfg["opencv_enabled"]:
        backend = "disabled"
    elif cfg["use_hw_accel"] and have_ocl:
        backend = "opencl"
    else:
        backend = "cpu"
    return {
        "ok": True,
        "config": cfg,
        "hardware": {
            "cv2_installed": has_cv,
            "cv2_version": cv_ver,
            "have_opencl": have_ocl,
            "dri_render": dri_render,
            "kfd": kfd,
            "vaapi_driver": vaapi_ok,
            "ffmpeg_installed": ffmpeg_ok,
            "yunet_ready": yunet_ok,
            "sface_ready": sface_ok,
            "active_backend": backend,
        },
    }


def reset_face_clusters() -> dict:
    with _LOCK:
        c = _conn()
        c.execute("DELETE FROM face_clusters")
        c.execute("DELETE FROM face_instances")
        c.execute("DELETE FROM face_scanned_files")
        c.commit()
        c.close()
    if os.path.isdir(FACES_DIR):
        for fn in os.listdir(FACES_DIR):
            fp = os.path.join(FACES_DIR, fn)
            if os.path.isfile(fp):
                try:
                    os.remove(fp)
                except OSError:
                    pass
    _FACE_STATE.update({"running": False, "processed": 0, "total": 0, "faces_found": 0, "message": "已清空旧簇，可点击扫描使用新模型重聚", "updated_at": int(time.time())})
    return {"ok": True}


def _run_face_clustering(limit: int = 120, sim_threshold: float | None = None) -> None:
    ai_cfg = _get_ai_cfg()
    if not ai_cfg["opencv_enabled"]:
        _FACE_STATE.update({"running": False, "message": "OpenCV 人脸识别已在设置中禁用", "updated_at": int(time.time())})
        return
    if not _FACE_LOCK.acquire(blocking=False):
        return
    try:
        import cv2
        import numpy as np
        from PIL import Image, ImageOps
    except Exception as exc:
        _FACE_STATE.update({"running": False, "message": f"缺少 OpenCV/NumPy 依赖: {exc}", "updated_at": int(time.time())})
        _FACE_LOCK.release()
        return

    try:
        os.makedirs(FACES_DIR, exist_ok=True)
        try:
            if ai_cfg["use_hw_accel"] and cv2.ocl.haveOpenCL():
                cv2.ocl.setUseOpenCL(True)
                target_id = getattr(cv2.dnn, "DNN_TARGET_OPENCL", 0)
            else:
                cv2.ocl.setUseOpenCL(False)
                target_id = getattr(cv2.dnn, "DNN_TARGET_CPU", 0)
        except Exception:
            target_id = 0

        models_dir = os.path.join(CACHE_DIR, "models")
        yunet_path = os.path.join(models_dir, "face_detection_yunet_2023mar.onnx")
        sface_path = os.path.join(models_dir, "face_recognition_sface_2021dec.onnx")
        use_yunet = os.path.isfile(yunet_path) and os.path.getsize(yunet_path) > 100000 and hasattr(cv2, "FaceDetectorYN")
        use_sface = use_yunet and os.path.isfile(sface_path) and os.path.getsize(sface_path) > 10_000_000 and hasattr(cv2, "FaceRecognizerSF")
        sface_rec = None
        if use_sface:
            try:
                sface_rec = cv2.FaceRecognizerSF.create(sface_path, "", 0, target_id)
            except Exception:
                sface_rec = cv2.FaceRecognizerSF.create(sface_path, "")
        eff_thresh = float(sim_threshold) if sim_threshold is not None else (ai_cfg["sface_threshold"] if use_sface else 0.66)

        cascade_cands = [
            os.path.join(models_dir, "haarcascade_frontalface_default.xml"),
            os.path.join(getattr(getattr(cv2, "data", None), "haarcascades", ""), "haarcascade_frontalface_default.xml"),
        ]
        detector = None
        if not use_yunet:
            cp = next((p for p in cascade_cands if p and os.path.isfile(p) and os.path.getsize(p) > 100000), "")
            if not cp:
                raise RuntimeError("未找到人脸检测模型 (yunet.onnx 或 haarcascade_frontalface_default.xml)")
            detector = cv2.CascadeClassifier(cp)
            if detector.empty():
                raise RuntimeError("OpenCV Haar 人脸模型加载失败")
        engine_name = "opencv-yunet-sface" if sface_rec else ("opencv-yunet-embed" if use_yunet else "opencv-haar-embed")

        _FACE_STATE.update({"running": True, "processed": 0, "total": 0, "faces_found": 0, "message": "准备读取待聚类照片…", "updated_at": int(time.time())})
        from config.shared_config import ensure_config
        roots = ((ensure_config().get("photo") or {}).get("roots") or ["/media/photo"])

        # Prefer photos already indexed in geo_cache.db (recent first, non_scenic = 0)
        candidates: list[str] = []
        with _LOCK:
            c = _conn()
            seen = {r[0] for r in c.execute("SELECT rel FROM face_scanned_files").fetchall()}
            clusters = []
            for r in c.execute("SELECT id, label, centroid_json, cover_file, count FROM face_clusters").fetchall():
                try:
                    clusters.append({
                        "id": r["id"], "label": r["label"],
                        "centroid": json.loads(r["centroid_json"]),
                        "cover_file": r["cover_file"], "count": int(r["count"]),
                    })
                except Exception:
                    pass
            c.close()

        if os.path.isfile(GEO_DB):
            gc = sqlite3.connect(GEO_DB, timeout=10)
            for row in gc.execute(
                "SELECT rel_path FROM file_meta_cache WHERE rel_path LIKE 'media/%' AND non_scenic = 0 ORDER BY ym DESC LIMIT 5000"
            ):
                rp = str(row[0] or "").strip()
                if rp and rp not in seen and rp.lower().endswith((".jpg", ".jpeg", ".png", ".webp")):
                    candidates.append(rp)
                    if len(candidates) >= limit:
                        break
            gc.close()

        if len(candidates) < limit and os.path.isfile(CATALOG_PATH):
            with open(CATALOG_PATH, "r", encoding="utf-8", errors="ignore") as f:
                for ln in f:
                    rp = ln.split("|", 1)[0].strip() if "|" in ln else ln.strip()
                    if rp and rp not in seen and rp not in candidates and rp.lower().endswith((".jpg", ".jpeg", ".png", ".webp")):
                        candidates.append(rp)
                        if len(candidates) >= limit:
                            break

        _FACE_STATE["total"] = len(candidates)
        processed = 0
        faces_found = 0
        now = int(time.time())

        for rel in candidates:
            fp = _resolve_photo_path(rel, roots)
            processed += 1
            if not fp:
                continue
            try:
                with Image.open(fp) as pim:
                    pim = ImageOps.exif_transpose(pim).convert("RGB")
                    pim.thumbnail((960, 960))
                    arr = np.array(pim)
                bgr = cv2.cvtColor(arr, cv2.COLOR_RGB2BGR)
                det_rows = []
                if use_yunet:
                    yn = cv2.FaceDetectorYN.create(yunet_path, "", (bgr.shape[1], bgr.shape[0]), 0.72, 0.3, 5000)
                    _, dets = yn.detect(bgr)
                    rects = []
                    if dets is not None:
                        for d in dets:
                            rects.append((int(d[0]), int(d[1]), int(d[2]), int(d[3])))
                            det_rows.append(d)
                else:
                    gray = cv2.cvtColor(bgr, cv2.COLOR_BGR2GRAY)
                    gray_eq = cv2.equalizeHist(gray)
                    min_sz = max(44, min(gray.shape[0], gray.shape[1]) // 14)
                    rects = detector.detectMultiScale(gray_eq, scaleFactor=1.15, minNeighbors=5, minSize=(min_sz, min_sz))
            except Exception:
                rects = []
                det_rows = []

            file_faces = 0
            inst_rows = []
            for idx_f, (x, y, w, h) in enumerate(rects[:6] if len(rects) else []):
                # Tight sanity check on aspect ratio
                ar = w / max(1.0, float(h))
                if not (0.7 <= ar <= 1.45):
                    continue
                pad = int(min(w, h) * 0.18)
                x0 = max(0, int(x) - pad)
                y0 = max(0, int(y) - pad)
                x1 = min(bgr.shape[1], int(x + w) + pad)
                y1 = min(bgr.shape[0], int(y + h) + pad)
                crop = bgr[y0:y1, x0:x1]
                if crop.size == 0:
                    continue
                # Quick variance check to reject flat false positives
                if float(cv2.cvtColor(crop, cv2.COLOR_BGR2GRAY).std()) < 18.0:
                    continue

                if sface_rec is not None and idx_f < len(det_rows):
                    try:
                        aligned = sface_rec.alignCrop(bgr, det_rows[idx_f])
                        feat = sface_rec.feature(aligned).flatten().astype(np.float32)
                        feat = feat / (np.linalg.norm(feat) + 1e-9)
                        emb = [round(float(v), 5) for v in feat.tolist()]
                    except Exception:
                        emb = _compute_face_embedding(cv2, np, bgr[y:y + h, x:x + w])
                else:
                    emb = _compute_face_embedding(cv2, np, bgr[y:y + h, x:x + w])
                best_cl = None
                best_sim = -1.0
                for cl in clusters:
                    if len(cl["centroid"]) != len(emb):
                        continue
                    s = _cosine_sim(emb, cl["centroid"])
                    if s > best_sim:
                        best_sim = s
                        best_cl = cl

                import hashlib as _hl
                crop_name = f"f_{_hl.md5((rel + ':' + str(idx_f)).encode('utf-8')).hexdigest()[:12]}.jpg"
                crop_path = os.path.join(FACES_DIR, crop_name)
                try:
                    avatar = cv2.resize(crop, (128, 128))
                    cv2.imwrite(crop_path, avatar, [int(cv2.IMWRITE_JPEG_QUALITY), 85])
                except Exception:
                    crop_name = ""

                if best_cl and best_sim >= eff_thresh:
                    cid = best_cl["id"]
                    n_old = best_cl["count"]
                    # Moving-average centroid update
                    new_c = [(o * n_old + e) / (n_old + 1) for o, e in zip(best_cl["centroid"], emb)]
                    norm = (sum(v * v for v in new_c) ** 0.5) + 1e-9
                    best_cl["centroid"] = [round(v / norm, 5) for v in new_c]
                    best_cl["count"] = n_old + 1
                    if not best_cl["cover_file"] and crop_name:
                        best_cl["cover_file"] = crop_name
                else:
                    cid = f"person_{len(clusters) + 1}"
                    new_cl = {
                        "id": cid,
                        "label": f"人物 {len(clusters) + 1}",
                        "centroid": emb,
                        "cover_file": crop_name,
                        "count": 1,
                    }
                    clusters.append(new_cl)
                    best_sim = 1.0

                inst_rows.append((rel, cid, crop_name, json.dumps([int(x), int(y), int(w), int(h)]), round(best_sim, 3), now))
                file_faces += 1
                faces_found += 1

            with _LOCK:
                c = _conn()
                c.execute("INSERT OR REPLACE INTO face_scanned_files (rel, faces_count, scanned_at) VALUES (?, ?, ?)", (rel, file_faces, now))
                for ir in inst_rows:
                    c.execute(
                        "INSERT OR IGNORE INTO face_instances (rel, cluster_id, crop_file, box_json, sim, scanned_at) VALUES (?, ?, ?, ?, ?, ?)",
                        ir,
                    )
                for cl in clusters:
                    # Preserve user-assigned labels when updating existing clusters
                    c.execute(
                        "INSERT OR IGNORE INTO face_clusters (id, label, centroid_json, cover_file, count, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                        (cl["id"], cl["label"], json.dumps(cl["centroid"]), cl["cover_file"], cl["count"], now),
                    )
                    c.execute(
                        "UPDATE face_clusters SET centroid_json = ?, cover_file = CASE WHEN cover_file = '' THEN ? ELSE cover_file END, count = ?, updated_at = ? WHERE id = ?",
                        (json.dumps(cl["centroid"]), cl["cover_file"], cl["count"], now, cl["id"]),
                    )
                c.commit()
                c.close()

            if processed % 10 == 0 or processed == len(candidates):
                _FACE_STATE.update({
                    "processed": processed, "faces_found": faces_found,
                    "message": f"已检测 {processed}/{len(candidates)} 张 · 发现 {faces_found} 人脸 · {len(clusters)} 簇",
                    "updated_at": int(time.time()),
                })

        _FACE_STATE.update({
            "running": False, "processed": processed, "faces_found": faces_found,
            "message": f"本轮完成 {processed} 张 · 新增人脸 {faces_found} 个 · 人物簇 {len(clusters)} 个",
            "updated_at": int(time.time()),
        })
    except Exception as exc:
        _FACE_STATE.update({"running": False, "message": f"人脸聚类异常: {exc}", "updated_at": int(time.time())})
    finally:
        _FACE_LOCK.release()


def start_face_scan_background(limit: int = 80) -> bool:
    if _FACE_LOCK.locked():
        return False
    threading.Thread(
        target=_run_face_clustering,
        kwargs={"limit": max(10, min(500, int(limit or 80)))},
        daemon=True,
    ).start()
    return True


def rename_face_cluster(cluster_id: str, label: str) -> dict:
    cid = str(cluster_id or "").strip()[:48]
    lbl = str(label or "").strip()[:32]
    if not cid or not lbl:
        return {"ok": False, "error": "人物 ID 或名称不能为空"}
    with _LOCK:
        c = _conn()
        cur = c.execute("UPDATE face_clusters SET label = ?, updated_at = ? WHERE id = ?", (lbl, int(time.time()), cid))
        c.commit()
        c.close()
    if cur.rowcount == 0:
        return {"ok": False, "error": "人物簇不存在"}
    return {"ok": True, "id": cid, "label": lbl}


def get_face_crop_bytes(cluster_id: str) -> bytes | None:
    cid = str(cluster_id or "").strip()
    if not re.match(r"^[A-Za-z0-9._-]+$", cid):
        return None
    with _LOCK:
        c = _conn()
        row = c.execute("SELECT cover_file FROM face_clusters WHERE id = ?", (cid,)).fetchone()
        c.close()
    if not row or not row["cover_file"]:
        return None
    fn = os.path.basename(str(row["cover_file"]))
    fp = os.path.join(FACES_DIR, fn)
    if not os.path.isfile(fp):
        return None
    return open(fp, "rb").read()


def get_face_clusters() -> dict:
    """Return real OpenCV face clusters + status."""
    has_cv = _has_cv2()
    if not has_cv:
        return {
            "ok": True,
            "installed": False,
            "engine": "none",
            "clusters": [],
            "scan_state": dict(_FACE_STATE),
            "note": "未检测到 OpenCV，请检查 site-ext。",
        }
    with _LOCK:
        c = _conn()
        scanned_files = c.execute("SELECT COUNT(*) FROM face_scanned_files").fetchone()[0]
        rows = c.execute("SELECT id, label, cover_file, count, updated_at FROM face_clusters ORDER BY count DESC LIMIT 40").fetchall()
        clusters_out = []
        for r in rows:
            rels = [x[0] for x in c.execute(
                "SELECT DISTINCT rel FROM face_instances WHERE cluster_id = ? ORDER BY scanned_at DESC LIMIT 60",
                (r["id"],),
            ).fetchall()]
            clusters_out.append({
                "id": r["id"],
                "label": r["label"],
                "count": int(r["count"]),
                "photo_count": len(rels),
                "cover_url": f"/display/hub/curator/faces/crop?id={r['id']}" if r["cover_file"] else "",
                "rels": rels,
            })
        c.close()
    hw = get_ai_hw_status()
    sf_ok = hw["hardware"]["sface_ready"]
    yn_ok = hw["hardware"]["yunet_ready"]
    eng = "opencv-yunet-sface" if sf_ok else ("opencv-yunet-embed" if yn_ok else "opencv-haar-embed")
    return {
        "ok": True,
        "installed": True,
        "enabled": hw["config"]["opencv_enabled"],
        "engine": eng,
        "backend": hw["hardware"]["active_backend"],
        "hardware": hw["hardware"],
        "config": hw["config"],
        "scanned_files": scanned_files,
        "clusters": clusters_out,
        "scan_state": dict(_FACE_STATE),
        "note": (
            "已启用 SFace ONNX 128维深度人脸向量 + YuNet 五点对齐聚类。"
            if sf_ok else "基于 OpenCV YuNet/Haar 真实人脸检测与归一视觉特征聚类；放入 SFace ONNX 后自动升级为深度向量。"
        ),
    }


def get_then_vs_now_compare(window_days: int = 0) -> dict:
    """Build real '去年/往年今天 vs 今年今天' side-by-side comparison pairs from geo_cache.db."""
    if not os.path.isfile(GEO_DB):
        return {"ok": False, "error": "geo_cache.db missing"}
    today = datetime.date.today()
    used_win = 0
    rows: list[tuple] = []

    c = sqlite3.connect(GEO_DB, timeout=10)
    try:
        for win in ([window_days] if window_days > 0 else [0, 3, 7, 15, 30]):
            mmdds = set()
            for off in range(-win, win + 1):
                d = today + datetime.timedelta(days=off)
                mmdds.add(d.strftime("%m%d"))
            ph = ",".join("?" for _ in mmdds)
            found = c.execute(
                f"SELECT rel_path, location_name, ym, mmdd, width, height FROM file_meta_cache "
                f"WHERE mmdd IN ({ph}) AND rel_path LIKE 'media/%' AND non_scenic = 0 "
                f"ORDER BY (CASE WHEN location_name != '' THEN 0 ELSE 1 END), ym DESC LIMIT 200",
                tuple(mmdds),
            ).fetchall()
            years = {str(r[2] or "")[:4] for r in found if r[2]}
            if len(years) >= 2:
                rows = found
                used_win = win
                break
    finally:
        c.close()

    if not rows:
        return {"ok": False, "error": "暂无跨年份同日照片"}

    by_year: dict[str, list[dict]] = {}
    for rel, loc, ym, mmdd, w, h in rows:
        yr = str(ym or "")[:4]
        if not yr.isdigit():
            continue
        dt_str = f"{yr}-{mmdd[:2]}-{mmdd[2:]}" if mmdd and len(mmdd) == 4 else str(ym)
        by_year.setdefault(yr, []).append({
            "rel": rel,
            "year": int(yr),
            "date": dt_str,
            "location": loc or "",
            "width": int(w or 0),
            "height": int(h or 0),
            "url": f"/{rel}",
            "thumbUrl": f"/thumb/{rel}",
        })

    years_sorted = sorted(by_year.keys(), reverse=True)
    if len(years_sorted) < 2:
        return {"ok": False, "error": "年份数量不足"}

    def _pick_best(yr: str) -> dict:
        lst = by_year[yr]
        # Prefer exact today mmdd and scenic location
        t_mmdd = today.strftime("%m%d")
        exact = [x for x in lst if x["date"].endswith(f"{t_mmdd[:2]}-{t_mmdd[2:]}")]
        pool = exact or lst
        return pool[0]

    # Build multiple comparison pairs so UI can cycle!
    pairs = []
    newest_y = years_sorted[0]
    right_default = _pick_best(newest_y)
    for older_y in years_sorted[1:6]:
        left = _pick_best(older_y)
        span = int(newest_y) - int(older_y)
        pairs.append({
            "span_years": span,
            "title": f"{older_y} vs {newest_y} · 时光对照",
            "subtitle": f"相隔 {span} 年 · {'同日' if used_win == 0 else f'±{used_win}天内'}{(' · ' + right_default['location']) if right_default['location'] else ''}",
            "left": left,
            "right": right_default,
        })

    best = pairs[0]
    return {
        "ok": True,
        "window_days": used_win,
        "years_available": [int(y) for y in years_sorted],
        **best,
        "pairs": pairs,
    }
