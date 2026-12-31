#!/usr/bin/env python3
"""Dedicated HTTP route dispatcher for FramePad v0.5.19+ expansion features.
Keeps photo_server.py small while serving /remote/, /studio/, /media/transcode, and /display/hub/ext/*.
"""
from __future__ import annotations

import os
import urllib.parse

from config.shared_config import BASE_DIR
from services import family_hub as _fh
from services import video_transcoder as _vt
from services import vision_and_ops_hub as _vo

STATIC_DIR = os.path.join(BASE_DIR, "static")


def _serve_file(handler, file_path: str, content_type: str, cache_control: str = "no-cache", download_name: str = "") -> None:
    if not file_path or not os.path.isfile(file_path):
        handler.send_response(404)
        handler.end_headers()
        return
    fsize = os.path.getsize(file_path)
    start, end = 0, fsize - 1
    is_partial = False
    rng = str(handler.headers.get("Range") or "").strip()
    if rng.startswith("bytes=") and fsize > 0 and content_type.startswith(("video/", "audio/")):
        spec = rng[6:].split(",", 1)[0].strip()
        if "-" in spec:
            sp, ep = spec.split("-", 1)
            try:
                if sp:
                    start = int(sp)
                    end = int(ep) if ep else fsize - 1
                elif ep:
                    start = max(0, fsize - int(ep))
                if 0 <= start <= end < fsize:
                    is_partial = True
                else:
                    start, end = 0, fsize - 1
            except ValueError:
                start, end = 0, fsize - 1
    send_len = (end - start + 1) if fsize > 0 else 0
    handler.send_response(206 if is_partial else 200)
    handler.send_header("Content-Type", content_type)
    handler.send_header("Cache-Control", cache_control)
    handler.send_header("X-Content-Type-Options", "nosniff")
    if content_type.startswith(("video/", "audio/")):
        handler.send_header("Accept-Ranges", "bytes")
    if download_name:
        handler.send_header("Content-Disposition", f'inline; filename="{download_name}"')
    if is_partial:
        handler.send_header("Content-Range", f"bytes {start}-{end}/{fsize}")
    handler.send_header("Content-Length", str(send_len))
    handler.end_headers()
    try:
        with open(file_path, "rb") as f:
            if start > 0:
                f.seek(start)
            left = send_len
            while left > 0:
                chunk = f.read(min(65536, left))
                if not chunk:
                    break
                handler.wfile.write(chunk)
                left -= len(chunk)
    except (BrokenPipeError, ConnectionResetError):
        pass


def handle_get(handler, path: str, web_prefix: str, qs: dict, pcfg: dict, resolve_media_fn) -> bool:
    """Return True if request was handled."""
    # Strip optional web_prefix for clean matching
    norm = path[len(web_prefix):] if path.startswith(f"{web_prefix}/") else path

    # Static pages: /remote/ and /studio/
    if norm in ("/remote", "/remote/"):
        _serve_file(handler, os.path.join(STATIC_DIR, "remote.html"), "text/html; charset=utf-8")
        return True
    if norm in ("/studio", "/studio/"):
        _serve_file(handler, os.path.join(STATIC_DIR, "hub_studio.html"), "text/html; charset=utf-8")
        return True

    # Media transcoding (on-demand H.264 VAAPI / libx264 MP4 preview)
    if norm == "/media/transcode":
        if not handler._check_display_auth(qs):
            handler._send_json({"ok": False, "error": "unauthorized"}, status=401)
            return True
        rel = (qs.get("rel", [""])[0] or "").strip()
        if not rel:
            handler._send_json({"ok": False, "error": "missing rel"}, status=400)
            return True
        try:
            max_h = int(qs.get("h", ["720"])[0] or 720)
            max_sec = int(qs.get("t", ["20"])[0] or 20)
        except ValueError:
            max_h, max_sec = 720, 20
        mute = qs.get("mute", ["1"])[0] != "0"
        src_p, _is_vid = resolve_media_fn(rel, pcfg)
        if not src_p:
            handler._send_json({"ok": False, "error": "video not found"}, status=404)
            return True
        out_p, info = _vt.transcode_video_cached(src_p, rel, max_height=max_h, max_sec=max_sec, mute=mute)
        if not out_p:
            handler._send_json({"ok": False, **info}, status=500)
            return True
        _serve_file(handler, out_p, "video/mp4", cache_control="public, max-age=86400")
        return True

    if not norm.startswith("/display/hub/ext/"):
        return False

    sub = norm[len("/display/hub/ext/"):]
    # Sync room & presence can be polled by LAN/authenticated clients
    if not handler._check_display_auth(qs):
        handler._send_json({"ok": False, "error": "unauthorized"}, status=401)
        return True

    if sub == "transcoder/status":
        handler._send_json(_vt.get_transcoder_status(), cache_sec=5)
        return True
    if sub == "recap/list":
        handler._send_json(_vt.list_recap_jobs(), cache_sec=0)
        return True
    if sub.startswith("recap/file/"):
        jid = urllib.parse.unquote(sub[len("recap/file/"):])
        fp = _vt.resolve_recap_file(jid)
        _serve_file(handler, fp or "", "video/mp4", cache_control="public, max-age=3600", download_name=f"{jid}.mp4")
        return True

    if sub == "kids":
        day = (qs.get("day", [""])[0] or "").strip()
        handler._send_json(_fh.get_kids_dashboard(day), cache_sec=0)
        return True
    if sub == "reminders":
        handler._send_json(_fh.list_reminders(), cache_sec=0)
        return True
    if sub == "stickers":
        tgt = (qs.get("client", [""])[0] or "").strip()
        handler._send_json(_fh.list_stickers(tgt), cache_sec=0)
        return True
    if sub.startswith("stickers/file/"):
        sid = urllib.parse.unquote(sub[len("stickers/file/"):])
        fp, mime = _fh.resolve_sticker_file(sid)
        _serve_file(handler, fp or "", mime or "application/octet-stream", cache_control="public, max-age=3600")
        return True

    if sub == "doorbell/history":
        handler._send_json(_vo.list_doorbell_history(40), cache_sec=0)
        return True
    if sub.startswith("doorbell/file/"):
        sid = urllib.parse.unquote(sub[len("doorbell/file/"):])
        fp = _vo.resolve_doorbell_snapshot(sid)
        _serve_file(handler, fp or "", "image/jpeg", cache_control="public, max-age=3600")
        return True
    if sub == "trips":
        handler._send_json(_vo.get_trips_and_footprints(), cache_sec=30)
        return True
    if sub == "search":
        q = (qs.get("q", [""])[0] or "").strip()
        try:
            lim = int(qs.get("limit", ["48"])[0] or 48)
        except ValueError:
            lim = 48
        handler._send_json(_vo.semantic_search_photos(q, limit=lim), cache_sec=0)
        return True
    if sub == "energy/heatmap":
        handler._send_json(_vo.get_energy_heatmap_and_advice(), cache_sec=30)
        return True
    if sub == "sync":
        handler._send_json(_vo.get_sync_state(), cache_sec=0)
        return True
    if sub == "presence":
        handler._send_json(_vo.get_presence_policy_status(), cache_sec=0)
        return True
    if sub == "ups":
        handler._send_json(_vo.get_ups_status(), cache_sec=10)
        return True
    if sub == "digest":
        handler._send_json(_vo.generate_weekly_digest(push=False), cache_sec=0)
        return True

    handler._send_json({"ok": False, "error": f"unknown ext GET route: {sub}"}, status=404)
    return True


def handle_post(handler, path: str, web_prefix: str, pcfg: dict, resolve_media_fn) -> bool:
    """Return True if request was handled. Auth already verified by PhotoIndexHandler.do_POST."""
    norm = path[len(web_prefix):] if path.startswith(f"{web_prefix}/") else path
    if not norm.startswith("/display/hub/ext/"):
        return False

    sub = norm[len("/display/hub/ext/"):]
    try:
        max_b = 4 * 1024 * 1024 if sub == "stickers" else 256 * 1024
        body = handler._read_json(max_bytes=max_b)

        if sub == "parcels/parse":
            handler._send_json(_fh.parse_parcel_sms(str(body.get("text") or ""), save=bool(body.get("save", False))))
            return True

        if sub == "kids/schedule":
            handler._send_json(_fh.save_kid_schedule(body))
            return True
        if sub == "kids/schedule/delete":
            handler._send_json(_fh.delete_kid_schedule(str(body.get("id") or "")))
            return True
        if sub == "kids/habits":
            handler._send_json(_fh.save_kid_habit(body))
            return True
        if sub == "kids/habits/delete":
            handler._send_json(_fh.delete_kid_habit(str(body.get("id") or "")))
            return True
        if sub == "kids/checkin":
            handler._send_json(_fh.toggle_kid_checkin(str(body.get("habit_id") or ""), str(body.get("day") or "")))
            return True

        if sub == "reminders":
            handler._send_json(_fh.save_reminder(body))
            return True
        if sub == "reminders/reset":
            handler._send_json(_fh.reset_consumable(str(body.get("id") or "")))
            return True
        if sub == "reminders/delete":
            handler._send_json(_fh.delete_reminder(str(body.get("id") or "")))
            return True

        if sub == "stickers":
            handler._send_json(_fh.save_sticker(body))
            return True
        if sub == "stickers/delete":
            handler._send_json(_fh.delete_sticker(str(body.get("id") or "")))
            return True

        if sub == "doorbell/delete":
            handler._send_json(_vo.delete_doorbell_snapshot(str(body.get("id") or "")))
            return True
        if sub == "sync":
            handler._send_json(_vo.update_sync_state(body))
            return True
        if sub == "presence":
            handler._send_json(_vo.save_presence_policy(body))
            return True
        if sub == "pve/action":
            handler._send_json(_vo.pve_guest_action(
                node=str(body.get("node") or ""),
                vmid=int(body.get("vmid") or 0),
                kind=str(body.get("kind") or "lxc"),
                action=str(body.get("action") or ""),
                confirm=bool(body.get("confirm", False)),
            ))
            return True
        if sub == "digest/push":
            handler._send_json(_vo.generate_weekly_digest(push=True))
            return True
        if sub == "backup/offsite":
            handler._send_json(_vo.run_offsite_backup_sync())
            return True

        if sub == "recap/create":
            rels = list(body.get("rels") or [])[:24]
            if not rels:
                # Auto-pick recent/matching images via semantic search
                q = str(body.get("query") or "2026").strip()
                res = _vo.semantic_search_photos(q, limit=16).get("results") or []
                rels = [x["rel"] for x in res if not x.get("is_video")][:12]
            paths = []
            for r in rels:
                p, is_v = resolve_media_fn(str(r), pcfg)
                if p and not is_v:
                    paths.append(p)
            handler._send_json(_vt.start_recap_job(
                paths,
                title=str(body.get("title") or "家庭精选回忆"),
                sec_per_photo=float(body.get("sec_per_photo") or 3.0),
            ))
            return True

        if sub == "print-pdf":
            rels = list(body.get("rels") or [])[:36]
            entries = []
            for item in rels:
                if isinstance(item, dict):
                    r = str(item.get("rel") or "")
                    cap = str(item.get("caption") or "")
                else:
                    r, cap = str(item), ""
                p, is_v = resolve_media_fn(r, pcfg)
                if p and not is_v:
                    entries.append({"path": p, "caption": cap or os.path.basename(r)})
            pdf_bytes, err = _vt.generate_print_pdf(
                entries,
                layout=str(body.get("layout") or "grid9"),
                title=str(body.get("title") or "FramePad 精选冲印"),
            )
            if not pdf_bytes:
                handler._send_json({"ok": False, "error": err}, status=400)
                return True
            handler.send_response(200)
            handler.send_header("Content-Type", "application/pdf")
            handler.send_header("Content-Disposition", 'attachment; filename="framepad-print.pdf"')
            handler.send_header("Content-Length", str(len(pdf_bytes)))
            handler.end_headers()
            handler.wfile.write(pdf_bytes)
            return True

        handler._send_json({"ok": False, "error": f"unknown ext POST route: {sub}"}, status=404)
        return True
    except Exception as exc:
        handler._send_json({"ok": False, "error": str(exc)}, status=400)
        return True
