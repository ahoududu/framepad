#!/usr/bin/env python3
import argparse
import concurrent.futures
from contextlib import closing
import datetime
import hashlib
import json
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

from config.shared_config import CACHE_DIR, ensure_config, get_config_mtime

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
    conn = sqlite3.connect(GEO_DB_PATH, timeout=5)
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
    for col in ("rel_path TEXT DEFAULT ''", "location_name TEXT DEFAULT ''"):
        try:
            conn.execute(f"ALTER TABLE file_meta_cache ADD COLUMN {col}")
        except sqlite3.OperationalError:
            pass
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
    m = re.search(r"(20\d{2})[-_]?(\d{2})[-_]?(\d{2})[_-](\d{2})(\d{2})(\d{2})?", name)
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
    m_p = re.match(r"P(\d)(\d{2})(\d{2})-(\d{2})(\d{2})", name)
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
        location_name = f"{lat:.2f}°N, {lon:.2f}°E"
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
                row = conn.execute("SELECT meta_json, rel_path FROM file_meta_cache WHERE file_key = ?", (file_key,)).fetchone()
                if row and row[0]:
                    cached = json.loads(row[0])
                    if "hasMotion" not in cached:
                        cached["hasMotion"] = (not is_video) and (_find_motion_mp4_offset(src) is not None)
                        conn.execute(
                            "UPDATE file_meta_cache SET meta_json = ?, rel_path = ?, location_name = ? WHERE file_key = ?",
                            (json.dumps(cached, ensure_ascii=False), rel_norm, cached.get("locationName") or "", file_key),
                        )
                        conn.commit()
                    elif not row[1] and rel_norm:
                        conn.execute(
                            "UPDATE file_meta_cache SET rel_path = ?, location_name = ? WHERE file_key = ?",
                            (rel_norm, cached.get("locationName") or "", file_key),
                        )
                        conn.commit()
                    return cached
        except Exception:
            pass

    captured_at = ""
    camera = ""
    lat = None
    lon = None

    if is_video:
        captured_at, lat, lon = _parse_mp4_meta(src)
    else:
        try:
            with Image.open(src) as img:
                ex = img.getexif()
                raw_dt = ex.get(36867) or ex.get(36868) or ex.get(306)
                exif_ifd = ex.get_ifd(34665) if 34665 in ex else None
                if not raw_dt and exif_ifd:
                    raw_dt = exif_ifd.get(36867) or exif_ifd.get(36868)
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
        except Exception:
            pass

    if not captured_at:
        captured_at = _parse_filename_time(os.path.basename(src))
    if not captured_at:
        captured_at = datetime.datetime.fromtimestamp(st.st_mtime).strftime("%Y-%m-%d %H:%M")

    location_name = _reverse_geocode(lat, lon) if (lat is not None and lon is not None) else ""
    has_motion = (not is_video) and (_find_motion_mp4_offset(src) is not None)
    meta = {
        "capturedAt": captured_at,
        "locationName": location_name,
        "cameraModel": camera,
        "lat": round(lat, 5) if lat is not None else None,
        "lon": round(lon, 5) if lon is not None else None,
        "hasMotion": has_motion,
    }
    if location_name or captured_at:
        with _GEO_LOCK:
            try:
                with closing(_geo_db()) as conn:
                    conn.execute(
                        "INSERT OR REPLACE INTO file_meta_cache(file_key, meta_json, updated_at, rel_path, location_name) VALUES (?, ?, ?, ?, ?)",
                        (file_key, json.dumps(meta, ensure_ascii=False), time.time(), rel_norm, location_name),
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
    with _GEO_LOCK:
        try:
            with closing(_geo_db()) as conn:
                rows = conn.execute(
                    "SELECT rel_path FROM file_meta_cache WHERE location_name LIKE ? AND rel_path != ''",
                    (f"%{q}%",),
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
        if seed <= 0 or prev_total != total or cursor >= total:
            seed = random.SystemRandom().randint(1, 2_147_483_647)
            cursor = 0

        idx_list = list(range(total))
        random.Random(seed).shuffle(idx_list)
        chosen_idx = idx_list[cursor : cursor + take_n]
        next_cursor = cursor + len(chosen_idx)

        # If reaching the end cleanly and total > take_n, persist next_cursor >= total so next call reshuffles
        _DECK_CACHE[deck_key] = (seed, next_cursor, total)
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
    allowed_exts = {str(e).lower() for e in pcfg.get("allowed_exts", [".jpg", ".jpeg", ".png", ".webp", ".bmp", ".heic"])}
    ext = os.path.splitext(sub_rel)[1].lower()
    if ext not in allowed_exts:
        return None
    cand_real = os.path.realpath(os.path.join(root_real, sub_rel))
    if not cand_real.startswith(root_real + os.sep):
        return None
    if not os.path.isfile(cand_real):
        return None
    return cand_real


def get_or_build_thumb(rel_encoded: str, pcfg: dict) -> tuple[bytes, str] | None:
    src = resolve_media_file(rel_encoded, pcfg)
    if not src:
        return None
    st = os.stat(src)
    max_w = max(480, min(3840, int(pcfg.get("thumb_max_width", 2048) or 2048)))
    quality = max(50, min(95, int(pcfg.get("thumb_quality", 84) or 84)))
    key = hashlib.sha1(f"{src}|{st.st_mtime_ns}|{max_w}|{quality}".encode("utf-8")).hexdigest()
    thumb_path = os.path.join(THUMB_DIR, key[:2], f"{key}.jpg")

    if os.path.isfile(thumb_path):
        try:
            os.utime(thumb_path, None)
            with open(thumb_path, "rb") as f:
                return f.read(), "image/jpeg"
        except FileNotFoundError:
            pass

    lock = get_key_lock(key)
    with lock:
        if os.path.isfile(thumb_path):
            try:
                with open(thumb_path, "rb") as f:
                    return f.read(), "image/jpeg"
            except FileNotFoundError:
                pass
        tmp = f"{thumb_path}.{os.getpid()}.{threading.get_ident()}.tmp"
        try:
            os.makedirs(os.path.dirname(thumb_path), exist_ok=True)
            with Image.open(src) as img:
                img = ImageOps.exif_transpose(img)
                if img.mode not in ("RGB", "L"):
                    img = img.convert("RGB")
                elif img.mode == "L":
                    img = img.convert("RGB")
                if max(img.size) > max_w:
                    img.thumbnail((max_w, max_w), Image.Resampling.LANCZOS)
                img.save(tmp, format="JPEG", quality=quality, optimize=True, progressive=True)
            os.replace(tmp, thumb_path)
            maybe_evict_thumbs(int(pcfg.get("thumb_cache_max_mb", 512) or 512))
            with open(thumb_path, "rb") as f:
                return f.read(), "image/jpeg"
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
        except Exception:
            pass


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


def filter_catalog_entries(entries: list[str], q: str = "", mmdd: str = "", loc: str = "", bad_set: set[str] | None = None) -> list[str]:
    out = entries
    if bad_set:
        out = [rel for rel in out if unquote(rel).lstrip("/") not in bad_set]
    q_norm = (q or "").strip().lower()
    if q_norm:
        out = [rel for rel in out if q_norm in unquote(rel).lower()]
    mmdd_clean = re.sub(r"[^0-9]", "", mmdd or "")
    if len(mmdd_clean) == 4:
        mm, dd = mmdd_clean[:2], mmdd_clean[2:]
        pat = re.compile(rf"(?:19|20)\d{{2}}[-_/]?{mm}[-_/]?{dd}(?:[^0-9]|$)")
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

        thumb_rel = None
        if path.startswith("/thumb/"):
            thumb_rel = path[len("/thumb/"):]
        elif path.startswith(f"{web_prefix}/thumb/"):
            thumb_rel = path[len(f"{web_prefix}/thumb/"):]

        if thumb_rel is not None:
            res = get_or_build_thumb(thumb_rel, pcfg)
            if res is None:
                self.send_response(404)
                self.end_headers()
                return
            data, ctype = res
            max_age = max(0, int(pcfg.get("cache_max_age_sec", 604800) or 0))
            self.send_response(200)
            self.send_header("Content-Type", ctype)
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", f"public, max-age={max_age}" if max_age > 0 else "no-cache")
            self.end_headers()
            self.wfile.write(data)
            return

        if path == "/meta" or path == f"{web_prefix}/meta":
            qs = parse_qs(parsed.query)
            target = (qs.get("url") or qs.get("path") or [""])[0]
            meta = extract_media_metadata(target, pcfg) if target else None
            payload = json.dumps(meta or {}, ensure_ascii=False).encode("utf-8")
            self.send_response(200 if meta else 404)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(payload)))
            self.send_header("Cache-Control", "public, max-age=86400")
            self.end_headers()
            self.wfile.write(payload)
            return

        if path == "/cities" or path == f"{web_prefix}/cities":
            cities = list_cached_cities()
            payload = json.dumps({"ok": True, "cities": cities}, ensure_ascii=False).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Content-Length", str(len(payload)))
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            self.wfile.write(payload)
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
            self.send_response(200)
            self.send_header("Content-Type", "video/mp4")
            self.send_header("Content-Length", str(len(mp4_bytes)))
            self.send_header("Cache-Control", "public, max-age=604800")
            self.end_headers()
            self.wfile.write(mp4_bytes)
            return

        if path not in ("/", "/photos.txt"):
            self.send_response(404)
            self.end_headers()
            return

        qs = parse_qs(parsed.query)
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

        if not items and (not videos or ratio_pct == 0):
            self.send_response(200)
            self.send_header("Content-Type", "text/plain; charset=utf-8")
            self.send_header("Cache-Control", "no-store")
            self.end_headers()
            return

        v_target = int(round(limit * ratio_pct / 100.0)) if ratio_pct > 0 else 0
        if ratio_pct > 0 and v_target == 0 and limit >= 5:
            v_target = 1
        p_target = max(0, limit - v_target)

        q_filter = qs.get("q", [""])[0]
        mmdd_filter = qs.get("mmdd", [""])[0]
        loc_filter = qs.get("loc", [""])[0]
        client_id = (
            qs.get("client", [None])[0]
            or self.headers.get("X-FramePad-Client")
            or self.headers.get("X-Forwarded-For")
            or self.client_address[0]
            or "default"
        ).split(",")[0].strip()[:48] or "default"
        bad_set = _load_bad_media_set()
        filtered_items = filter_catalog_entries(items, q_filter, mmdd_filter, loc_filter, bad_set)
        filtered_videos = filter_catalog_entries(videos, q_filter, mmdd_filter, loc_filter, None)
        if not filtered_videos:
            v_target = 0
            p_target = limit

        p_progress = ""
        if order in ("seq", "sequential"):
            sampled_p = filtered_items[:p_target]
            sampled_v = filtered_videos[:v_target]
            p_progress = f"{len(sampled_p)}/{len(filtered_items)}"
        else:
            filt_sig = f"{q_filter}|{mmdd_filter}|{loc_filter}"
            sampled_p, p_cursor, p_total = deal_shuffle_deck(filtered_items, p_target, f"{client_id}|p|{filt_sig}")
            sampled_v, _, _ = deal_shuffle_deck(filtered_videos, v_target, f"{client_id}|v|{filt_sig}")
            if p_total > 0:
                p_progress = f"{p_cursor}/{p_total}"

        host = (
            self.headers.get("X-Forwarded-Host")
            or self.headers.get("Host")
            or socket.gethostname()
        )
        proto = self.headers.get("X-Forwarded-Proto") or "http"
        prefix = (self.headers.get("X-Forwarded-Prefix") or "").rstrip("/")

        normalized_p = [rel if rel.startswith("media") else "media/" + rel.lstrip("/") for rel in sampled_p]
        if use_thumb and normalized_p:
            raw_preload = pcfg.get("preload_count", 12)
            preload_n = max(0, min(30, int(12 if raw_preload is None else raw_preload)))
            if preload_n > 0:
                _WARM_EXECUTOR.submit(warm_thumbs_async, normalized_p[:preload_n], pcfg)

        route_mid = "/thumb/" if use_thumb else "/"
        p_urls = [f"{proto}://{host}{prefix}{route_mid}{rel}" for rel in normalized_p]
        v_urls = [f"{proto}://{host}{prefix}/{rel}" for rel in sampled_v]
        merged = interleave_media(p_urls, v_urls)

        body = "".join(u + "\n" for u in merged).encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("X-FramePad-Total-Photos", str(len(filtered_items)))
        self.send_header("X-FramePad-Total-Videos", str(len(filtered_videos)))
        if p_progress:
            self.send_header("X-FramePad-Deck-Progress", p_progress)
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)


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
        server = ThreadingHTTPServer(("127.0.0.1", args.port), PhotoIndexHandler)
        print(f"FramePad photo index server listening on 127.0.0.1:{args.port}", flush=True)
        server.serve_forever()


if __name__ == "__main__":
    main()
