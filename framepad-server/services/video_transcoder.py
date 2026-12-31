#!/usr/bin/env python3
"""FramePad Video Transcoder (VAAPI / libx264), Recap Reel Generator, and Printable PDF Export."""
from __future__ import annotations

import hashlib
import io
import json
import os
import shutil
import subprocess
import threading
import time
import uuid

from config.shared_config import CACHE_DIR, ensure_config

from concurrent.futures import ThreadPoolExecutor

VIDEO_CACHE_DIR = os.path.join(CACHE_DIR, "video_cache")
RECAP_DIR = os.path.join(CACHE_DIR, "recap_reels")
_TRANSCODE_LOCKS: dict[str, threading.Lock] = {}
_LOCK_GUARD = threading.Lock()
_RECAP_JOBS: dict[str, dict] = {}
_RECAP_LOCK = threading.Lock()
_PREWARM_EXEC = ThreadPoolExecutor(max_workers=1, thread_name_prefix="fp-vaapi-warm")
_PREWARM_INFLIGHT: set[str] = set()
_PREWARM_LOCK = threading.Lock()


def _get_file_lock(key: str) -> threading.Lock:
    with _LOCK_GUARD:
        lk = _TRANSCODE_LOCKS.get(key)
        if lk is None:
            lk = threading.Lock()
            _TRANSCODE_LOCKS[key] = lk
        return lk


def _ffmpeg_bin() -> str | None:
    return shutil.which("ffmpeg")


def _vaapi_ready() -> bool:
    ai_cfg = ensure_config().get("ai") or {}
    if not ai_cfg.get("vaapi_transcode", True):
        return False
    return os.path.exists("/dev/dri/renderD128") and bool(_ffmpeg_bin())


def _prune_dir(folder: str, max_mb: int) -> None:
    try:
        if not os.path.isdir(folder):
            return
        max_bytes = max(64, int(max_mb)) * 1024 * 1024
        entries = []
        total = 0
        for fn in os.listdir(folder):
            fp = os.path.join(folder, fn)
            if os.path.isfile(fp) and not fn.endswith(".tmp"):
                st = os.stat(fp)
                total += st.st_size
                entries.append((st.st_atime or st.st_mtime, st.st_size, fp))
        if total <= max_bytes:
            return
        entries.sort(key=lambda x: x[0])
        for _, sz, fp in entries:
            if total <= max_bytes * 0.85:
                break
            try:
                os.remove(fp)
                total -= sz
            except OSError:
                pass
    except Exception:
        pass


def get_transcoder_status() -> dict:
    ff = _ffmpeg_bin()
    v_count = 0
    v_bytes = 0
    if os.path.isdir(VIDEO_CACHE_DIR):
        for fn in os.listdir(VIDEO_CACHE_DIR):
            fp = os.path.join(VIDEO_CACHE_DIR, fn)
            if os.path.isfile(fp) and fn.endswith(".mp4"):
                v_count += 1
                v_bytes += os.path.getsize(fp)
    r_count = 0
    if os.path.isdir(RECAP_DIR):
        r_count = sum(1 for fn in os.listdir(RECAP_DIR) if fn.endswith(".mp4"))
    return {
        "ok": True,
        "ffmpeg_installed": bool(ff),
        "ffmpeg_path": ff or "",
        "vaapi_device": os.path.exists("/dev/dri/renderD128"),
        "vaapi_enabled": _vaapi_ready(),
        "video_cache_files": v_count,
        "video_cache_mb": round(v_bytes / (1024 * 1024), 2),
        "recap_count": r_count,
    }


def transcode_video_cached(
    src_path: str,
    rel_key: str,
    max_height: int = 720,
    max_sec: int = 20,
    mute: bool = True,
) -> tuple[str | None, dict]:
    """Transcode video to browser-friendly H.264 MP4 using VAAPI when available, with libx264 fallback."""
    ff = _ffmpeg_bin()
    if not ff:
        return None, {"error": "ffmpeg not installed"}
    if not src_path or not os.path.isfile(src_path):
        return None, {"error": "source video not found"}

    h_raw = int(720 if max_height is None else max_height)
    max_height = 1080 if h_raw >= 900 else (480 if h_raw <= 540 else 720)
    t_raw = int(20 if max_sec is None else max_sec)
    max_sec = max(0, min(300, t_raw))
    st = os.stat(src_path)
    sig = f"{rel_key}|{st.st_size}|{int(st.st_mtime)}|{max_height}|{max_sec}|{int(mute)}"
    hkey = hashlib.sha256(sig.encode("utf-8")).hexdigest()[:20]
    os.makedirs(VIDEO_CACHE_DIR, exist_ok=True)
    out_path = os.path.join(VIDEO_CACHE_DIR, f"{hkey}.mp4")

    if os.path.isfile(out_path) and os.path.getsize(out_path) > 1024:
        try:
            os.utime(out_path, None)
        except OSError:
            pass
        return out_path, {"cached": True, "encoder": "cache", "size": os.path.getsize(out_path)}

    lk = _get_file_lock(hkey)
    with lk:
        if os.path.isfile(out_path) and os.path.getsize(out_path) > 1024:
            return out_path, {"cached": True, "encoder": "cache", "size": os.path.getsize(out_path)}

        tmp_path = out_path + f".{os.getpid()}.tmp.mp4"
        t0 = time.time()
        enc_used = ""
        last_err = ""

        # Build attempts: VAAPI first if enabled, then CPU libx264 fallback
        attempts: list[tuple[str, list[str]]] = []
        time_args = ["-t", str(max_sec)] if max_sec > 0 else []
        audio_args = ["-an"] if mute else ["-c:a", "aac", "-b:a", "96k", "-ac", "2"]

        if _vaapi_ready():
            attempts.append((
                "h264_vaapi",
                [
                    ff, "-y", "-loglevel", "error",
                    "-vaapi_device", "/dev/dri/renderD128",
                    "-i", src_path,
                    *time_args,
                    "-vf", f"format=nv12,scale=-2:'min({max_height},ih)',hwupload",
                    "-c:v", "h264_vaapi", "-qp", "26",
                    *audio_args,
                    "-movflags", "+faststart",
                    tmp_path,
                ],
            ))

        attempts.append((
            "libx264",
            [
                ff, "-y", "-loglevel", "error",
                "-i", src_path,
                *time_args,
                "-vf", f"scale=-2:'min({max_height},ih)',format=yuv420p",
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "26",
                *audio_args,
                "-movflags", "+faststart",
                tmp_path,
            ],
        ))

        for name, cmd in attempts:
            try:
                proc = subprocess.run(cmd, capture_output=True, text=True, timeout=90)
                if proc.returncode == 0 and os.path.isfile(tmp_path) and os.path.getsize(tmp_path) > 1024:
                    os.replace(tmp_path, out_path)
                    enc_used = name
                    break
                last_err = (proc.stderr or "").strip()[:300]
            except Exception as exc:
                last_err = str(exc)[:300]
            finally:
                if os.path.exists(tmp_path):
                    try:
                        os.remove(tmp_path)
                    except OSError:
                        pass

        if not enc_used:
            return None, {"error": last_err or "transcode failed"}

        max_mb = int(((ensure_config().get("photo") or {}).get("video_cache_max_mb") or 1536))
        _prune_dir(VIDEO_CACHE_DIR, max_mb)
        return out_path, {
            "cached": False,
            "encoder": enc_used,
            "elapsed_sec": round(time.time() - t0, 2),
            "size": os.path.getsize(out_path),
        }


def prewarm_video_async(src_path: str, rel_key: str, max_height: int = 720, max_sec: int = 30, mute: bool = False) -> bool:
    """Queue a single background VAAPI transcode so the next video plays instantaneously."""
    if not src_path or not os.path.isfile(src_path):
        return False
    if not _vaapi_ready():
        return False
    dedup = f"{rel_key}|{max_height}|{max_sec}|{int(mute)}"
    with _PREWARM_LOCK:
        if dedup in _PREWARM_INFLIGHT or len(_PREWARM_INFLIGHT) >= 4:
            return False
        _PREWARM_INFLIGHT.add(dedup)

    def _job() -> None:
        try:
            transcode_video_cached(src_path, rel_key, max_height=max_height, max_sec=max_sec, mute=mute)
        except Exception:
            pass
        finally:
            with _PREWARM_LOCK:
                _PREWARM_INFLIGHT.discard(dedup)

    _PREWARM_EXEC.submit(_job)
    return True


def enforce_storage_budgets() -> dict:
    """Enforce disk budgets across thumbs, video_cache, and recap_reels."""
    pcfg = (ensure_config().get("photo") or {})
    v_max = int(pcfg.get("video_cache_max_mb") or 1536)
    r_max = int(pcfg.get("recap_cache_max_mb") or 512)
    _prune_dir(VIDEO_CACHE_DIR, v_max)
    _prune_dir(RECAP_DIR, r_max)
    return get_transcoder_status()


def list_recap_jobs() -> dict:
    os.makedirs(RECAP_DIR, exist_ok=True)
    saved = []
    for fn in sorted(os.listdir(RECAP_DIR), reverse=True):
        if not fn.endswith(".json"):
            continue
        try:
            with open(os.path.join(RECAP_DIR, fn), "r", encoding="utf-8") as f:
                meta = json.load(f)
            mp4 = os.path.join(RECAP_DIR, f"{meta['id']}.mp4")
            if os.path.isfile(mp4):
                meta["size"] = os.path.getsize(mp4)
                meta["ready"] = True
                saved.append(meta)
        except Exception:
            continue
    with _RECAP_LOCK:
        running = [dict(v) for v in _RECAP_JOBS.values() if v.get("state") in ("queued", "running")]
    return {"ok": True, "running": running, "reels": saved[:30]}


def resolve_recap_file(job_id: str) -> str | None:
    jid = os.path.basename(str(job_id or "")).strip()
    if not jid or not all(ch.isalnum() or ch in "-_" for ch in jid):
        return None
    fp = os.path.join(RECAP_DIR, f"{jid}.mp4")
    return fp if os.path.isfile(fp) else None


def start_recap_job(
    image_paths: list[str],
    title: str = "家庭精选回忆",
    sec_per_photo: float = 3.0,
    width: int = 1280,
    height: int = 720,
    bgm_path: str = "",
) -> dict:
    ff = _ffmpeg_bin()
    if not ff:
        return {"ok": False, "error": "ffmpeg 未安装"}
    valid = [p for p in image_paths if p and os.path.isfile(p)][:24]
    if len(valid) < 2:
        return {"ok": False, "error": "至少需要 2 张有效照片才能合成回忆短片"}

    sec_per_photo = max(1.5, min(6.0, float(sec_per_photo or 3.0)))
    job_id = "recap_" + time.strftime("%Y%m%d_%H%M%S") + "_" + uuid.uuid4().hex[:6]
    job = {
        "id": job_id,
        "title": str(title or "家庭精选回忆")[:48],
        "photo_count": len(valid),
        "sec_per_photo": sec_per_photo,
        "duration_sec": round(len(valid) * sec_per_photo, 1),
        "state": "queued",
        "encoder": "",
        "error": "",
        "created_at": int(time.time()),
        "ready": False,
    }
    with _RECAP_LOCK:
        _RECAP_JOBS[job_id] = job

    def _run() -> None:
        from PIL import Image, ImageDraw, ImageFont, ImageOps
        os.makedirs(RECAP_DIR, exist_ok=True)
        work_dir = os.path.join(RECAP_DIR, f".work_{job_id}")
        os.makedirs(work_dir, exist_ok=True)
        with _RECAP_LOCK:
            job["state"] = "running"
        try:
            # Normalize every frame onto a dark ambient canvas with Pillow (avoids ffmpeg filter crashes on EXIF/odd dims)
            frame_files: list[str] = []
            font = None
            for fpath in (
                "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
                "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
                "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            ):
                if os.path.isfile(fpath):
                    try:
                        font = ImageFont.truetype(fpath, 34)
                        break
                    except Exception:
                        pass
            for idx, src in enumerate(valid):
                with Image.open(src) as im:
                    im = ImageOps.exif_transpose(im).convert("RGB")
                    # Blurred fill background
                    bg = ImageOps.fit(im, (width, height), method=Image.Resampling.BILINEAR)
                    bg = bg.resize((max(64, width // 10), max(36, height // 10))).resize((width, height))
                    dark = Image.new("RGB", (width, height), (10, 14, 24))
                    canvas = Image.blend(bg, dark, 0.55)
                    fg = ImageOps.contain(im, (width - 48, height - 80), method=Image.Resampling.LANCZOS)
                    ox = (width - fg.width) // 2
                    oy = (height - fg.height) // 2
                    canvas.paste(fg, (ox, oy))
                    if idx == 0 and font is not None:
                        draw = ImageDraw.Draw(canvas, "RGBA")
                        draw.rectangle([(0, height - 86), (width, height)], fill=(0, 0, 0, 140))
                        draw.text((32, height - 64), f"{job['title']} · {len(valid)}张精选", fill=(255, 255, 255, 240), font=font)
                    out_f = os.path.join(work_dir, f"f_{idx:03d}.jpg")
                    canvas.save(out_f, "JPEG", quality=88)
                    frame_files.append(out_f)

            concat_p = os.path.join(work_dir, "list.txt")
            with open(concat_p, "w", encoding="utf-8") as cf:
                for ff_p in frame_files:
                    safe_p = ff_p.replace("'", "'\\''")
                    cf.write(f"file '{safe_p}'\n")
                    cf.write(f"duration {sec_per_photo}\n")
                safe_last = frame_files[-1].replace("'", "'\\''")
                cf.write(f"file '{safe_last}'\n")

            out_mp4 = os.path.join(RECAP_DIR, f"{job_id}.mp4")
            total_dur = len(frame_files) * sec_per_photo
            audio_inputs: list[str] = []
            audio_codec: list[str] = ["-an"]
            if bgm_path and os.path.isfile(bgm_path):
                audio_inputs = ["-stream_loop", "-1", "-i", bgm_path]
                audio_codec = ["-c:a", "aac", "-b:a", "96k", "-shortest"]

            attempts: list[tuple[str, list[str]]] = []
            if _vaapi_ready():
                attempts.append((
                    "h264_vaapi",
                    [
                        ff, "-y", "-loglevel", "error",
                        "-vaapi_device", "/dev/dri/renderD128",
                        "-f", "concat", "-safe", "0", "-i", concat_p,
                        *audio_inputs,
                        "-vf", "fps=24,format=nv12,hwupload",
                        "-c:v", "h264_vaapi", "-qp", "25",
                        *audio_codec,
                        "-t", f"{total_dur:.2f}",
                        "-movflags", "+faststart",
                        out_mp4,
                    ],
                ))
            attempts.append((
                "libx264",
                [
                    ff, "-y", "-loglevel", "error",
                    "-f", "concat", "-safe", "0", "-i", concat_p,
                    *audio_inputs,
                    "-vf", "fps=24,format=yuv420p",
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "24",
                    *audio_codec,
                    "-t", f"{total_dur:.2f}",
                    "-movflags", "+faststart",
                    out_mp4,
                ],
            ))
            ok_enc = ""
            err_txt = ""
            for enc_name, cmd in attempts:
                proc = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
                if proc.returncode == 0 and os.path.isfile(out_mp4) and os.path.getsize(out_mp4) > 4096:
                    ok_enc = enc_name
                    break
                err_txt = (proc.stderr or "").strip()[:300]
            if not ok_enc:
                raise RuntimeError(err_txt or "ffmpeg recap failed")

            with _RECAP_LOCK:
                job["state"] = "done"
                job["encoder"] = ok_enc
                job["ready"] = True
                job["size"] = os.path.getsize(out_mp4)
            with open(os.path.join(RECAP_DIR, f"{job_id}.json"), "w", encoding="utf-8") as jf:
                json.dump(job, jf, ensure_ascii=False, indent=2)
            _prune_dir(RECAP_DIR, 512)
        except Exception as exc:
            with _RECAP_LOCK:
                job["state"] = "error"
                job["error"] = str(exc)[:240]
        finally:
            shutil.rmtree(work_dir, ignore_errors=True)

    threading.Thread(target=_run, daemon=True).start()
    return {"ok": True, "job": job}


def generate_print_pdf(
    entries: list[dict],
    layout: str = "grid9",
    title: str = "FramePad 精选冲印",
) -> tuple[bytes | None, str]:
    """Generate a printable PDF sheet from local image paths using Pillow (no extra dependencies).
    layouts:
      - grid9: A4 3x3 photo grid
      - 6inch: 6x4 inch (4R) single-photo or 2-up sheet
      - polaroid: A4 2x2 polaroid cards with bottom caption strip
    """
    from PIL import Image, ImageDraw, ImageFont, ImageOps

    valid = [e for e in entries if e.get("path") and os.path.isfile(str(e["path"]))][:36]
    if not valid:
        return None, "没有找到可用于排版的有效图片"

    font_sm = None
    font_lg = None
    for fpath in (
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
        "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
        "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
    ):
        if os.path.isfile(fpath):
            try:
                font_sm = ImageFont.truetype(fpath, 24)
                font_lg = ImageFont.truetype(fpath, 34)
                break
            except Exception:
                pass

    layout = str(layout or "grid9").lower()
    if layout == "6inch":
        pw, ph = 1800, 1200  # 6x4 in @ 300dpi
        cols, rows, per_page = 1, 1, 1
        pad, gap, head_h, foot_extra = 24, 0, 0, 0
    elif layout == "polaroid":
        pw, ph = 1654, 2339  # A4 @ 200dpi
        cols, rows, per_page = 2, 2, 4
        pad, gap, head_h, foot_extra = 80, 56, 90, 130
    else:
        layout = "grid9"
        pw, ph = 1654, 2339  # A4 @ 200dpi
        cols, rows, per_page = 3, 3, 9
        pad, gap, head_h, foot_extra = 64, 32, 96, 44

    cell_w = (pw - pad * 2 - gap * (cols - 1)) // cols
    cell_h = (ph - head_h - pad * 2 - gap * (rows - 1)) // rows
    pages: list[Image.Image] = []

    for start in range(0, len(valid), per_page):
        chunk = valid[start : start + per_page]
        page = Image.new("RGB", (pw, ph), (255, 255, 255))
        draw = ImageDraw.Draw(page)
        if head_h > 0:
            draw.text((pad, 36), f"{title} · 第 {start // per_page + 1} 页", fill=(30, 38, 52), font=font_lg)
        for i, ent in enumerate(chunk):
            r = i // cols
            c = i % cols
            x0 = pad + c * (cell_w + gap)
            y0 = head_h + pad + r * (cell_h + gap)
            img_h = cell_h - foot_extra
            if layout == "polaroid":
                draw.rectangle([(x0, y0), (x0 + cell_w, y0 + cell_h)], fill=(250, 250, 252), outline=(215, 220, 228), width=3)
                ix0, iy0, iw, ih = x0 + 26, y0 + 26, cell_w - 52, img_h - 32
            else:
                ix0, iy0, iw, ih = x0, y0, cell_w, img_h
            try:
                with Image.open(ent["path"]) as im:
                    im = ImageOps.exif_transpose(im).convert("RGB")
                    fitted = ImageOps.fit(im, (max(40, iw), max(40, ih)), method=Image.Resampling.LANCZOS)
                page.paste(fitted, (ix0, iy0))
            except Exception:
                draw.rectangle([(ix0, iy0), (ix0 + iw, iy0 + ih)], fill=(235, 238, 242))
            cap = str(ent.get("caption") or "").strip()[:36]
            if cap and foot_extra > 0:
                tx = x0 + (26 if layout == "polaroid" else 4)
                ty = iy0 + ih + (28 if layout == "polaroid" else 10)
                draw.text((tx, ty), cap, fill=(75, 85, 99), font=font_sm)
        pages.append(page)

    buf = io.BytesIO()
    pages[0].save(buf, format="PDF", resolution=200.0, save_all=True, append_images=pages[1:])
    return buf.getvalue(), ""
