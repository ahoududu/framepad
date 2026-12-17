#!/usr/bin/env python3
import argparse
import concurrent.futures
import hashlib
import json
import mimetypes
import os
import random
import socket
import sys
import threading
import time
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

_KEY_LOCKS_GUARD = threading.Lock()
_KEY_LOCKS: dict[str, threading.Lock] = {}
_EVICT_LOCK = threading.Lock()
_LAST_EVICT_AT = 0.0
_WARM_EXECUTOR = concurrent.futures.ThreadPoolExecutor(max_workers=2)


def get_key_lock(key: str) -> threading.Lock:
    with _KEY_LOCKS_GUARD:
        lock = _KEY_LOCKS.get(key)
        if lock is None:
            if len(_KEY_LOCKS) > 1024:
                _KEY_LOCKS.clear()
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
        except OSError:
            pass
        with open(thumb_path, "rb") as f:
            return f.read(), "image/jpeg"

    lock = get_key_lock(key)
    with lock:
        if os.path.isfile(thumb_path):
            with open(thumb_path, "rb") as f:
                return f.read(), "image/jpeg"
        try:
            os.makedirs(os.path.dirname(thumb_path), exist_ok=True)
            tmp = f"{thumb_path}.{os.getpid()}.{threading.get_ident()}.tmp"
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
        except Exception:
            mime, _ = mimetypes.guess_type(src)
            with open(src, "rb") as f:
                return f.read(), (mime or "application/octet-stream")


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
            if v_mtime > 0 and v_mtime != self._vmtime:
                with open(VIDEO_CATALOG_PATH, "r", encoding="utf-8") as f:
                    self._videos = [line.strip() for line in f if line.strip()]
                self._vmtime = v_mtime
            return self._items, self._videos, self._cfg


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

        if order in ("seq", "sequential"):
            sampled_p = items[:p_target]
            sampled_v = videos[:v_target]
        else:
            sampled_p = random.sample(items, min(p_target, len(items))) if items and p_target > 0 else []
            sampled_v = random.sample(videos, min(v_target, len(videos))) if videos and v_target > 0 else []

        host = (
            self.headers.get("X-Forwarded-Host")
            or self.headers.get("Host")
            or socket.gethostname()
        )
        proto = self.headers.get("X-Forwarded-Proto") or "http"
        prefix = (self.headers.get("X-Forwarded-Prefix") or "").rstrip("/")

        normalized_p = [rel if rel.startswith("media") else "media/" + rel.lstrip("/") for rel in sampled_p]
        if use_thumb and normalized_p:
            preload_n = max(0, min(30, int(pcfg.get("preload_count", 12) or 12)))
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
