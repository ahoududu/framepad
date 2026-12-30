#!/usr/bin/env python3
"""FramePad Server self-updater (GitHub Releases + strict SHA256 verification + backup/rollback)."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tarfile
import threading
import time
import urllib.request

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if BASE_DIR not in sys.path:
    sys.path.insert(0, BASE_DIR)

from config.shared_config import BASE_DIR as FRAMEPAD_HOME, CACHE_DIR, LOGS_DIR, ensure_config

REPO_LATEST_URL = "https://api.github.com/repos/ahoududu/framepad/releases/latest"
VERSION_FILE = os.path.join(BASE_DIR, "VERSION")
UPDATES_DIR = os.path.join(os.path.dirname(CACHE_DIR), "updates")
BACKUPS_DIR = os.path.join(FRAMEPAD_HOME, "backups")
STATUS_FILE = os.path.join(UPDATES_DIR, "status.json")

_STATE_LOCK = threading.Lock()
_APPLY_LOCK = threading.Lock()


def get_local_version() -> str:
    for p in (os.path.join(FRAMEPAD_HOME, "VERSION"), VERSION_FILE):
        if os.path.isfile(p):
            try:
                v = open(p, "r", encoding="utf-8").read().strip().lstrip("vV")
                if v:
                    return v
            except OSError:
                pass
    return "0.5.10"


def compare_semver(a: str, b: str) -> int:
    def _parts(s: str) -> list[int]:
        clean = str(s or "").strip().lstrip("vV").split("-", 1)[0]
        out = []
        for tok in clean.split("."):
            m = re.match(r"^(\d+)", tok.strip())
            out.append(int(m.group(1)) if m else 0)
        return out or [0]

    pa, pb = _parts(a), _parts(b)
    n = max(len(pa), len(pb))
    for i in range(n):
        va = pa[i] if i < len(pa) else 0
        vb = pb[i] if i < len(pb) else 0
        if va != vb:
            return 1 if va > vb else -1
    return 0


def _load_status() -> dict:
    with _STATE_LOCK:
        if not os.path.isfile(STATUS_FILE):
            return {"state": "idle", "progress": 0, "message": "", "updated_at": 0, "latest": None}
        try:
            data = json.load(open(STATUS_FILE, "r", encoding="utf-8"))
            return data if isinstance(data, dict) else {"state": "idle", "progress": 0, "message": ""}
        except Exception:
            return {"state": "idle", "progress": 0, "message": ""}


def _save_status(**kwargs) -> dict:
    os.makedirs(UPDATES_DIR, exist_ok=True)
    with _STATE_LOCK:
        cur = {}
        if os.path.isfile(STATUS_FILE):
            try:
                cur = json.load(open(STATUS_FILE, "r", encoding="utf-8")) or {}
            except Exception:
                cur = {}
        cur.update(kwargs)
        cur["updated_at"] = int(time.time())
        tmp = f"{STATUS_FILE}.{os.getpid()}.tmp"
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(cur, f, ensure_ascii=False, indent=2)
            f.write("\n")
        os.replace(tmp, STATUS_FILE)
        return cur


def get_update_status() -> dict:
    cfg = ensure_config()
    upd_cfg = cfg.get("updater") or {}
    st = _load_status()
    return {
        "ok": True,
        "current_version": get_local_version(),
        "updater": {
            "auto_check": bool(upd_cfg.get("auto_check", True)),
            "auto_apply": bool(upd_cfg.get("auto_apply", False)),
            "check_interval_hours": max(1, min(168, int(upd_cfg.get("check_interval_hours", 12) or 12))),
        },
        **st,
    }


def _http_get_bytes(url: str, timeout: float = 20.0, headers: dict | None = None) -> bytes:
    if not str(url).startswith("https://"):
        raise ValueError(f"拒绝非 HTTPS 下载地址: {url}")
    req = urllib.request.Request(
        url,
        headers={
            "User-Agent": f"FramePad-Server/{get_local_version()}",
            "Accept": "application/vnd.github+json",
            **(headers or {}),
        },
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read()


def check_latest_release() -> dict:
    cur_ver = get_local_version()
    _save_status(state="checking", progress=0, message="正在检查 GitHub 最新版本…")
    try:
        raw = _http_get_bytes(REPO_LATEST_URL, timeout=15.0)
        dto = json.loads(raw.decode("utf-8"))
        tag = str(dto.get("tag_name") or "").strip()
        remote_ver = tag.lstrip("vV")
        assets = dto.get("assets") or []
        tar_asset = next(
            (a for a in assets if str(a.get("name") or "").lower().endswith("linux-server.tar.gz")),
            None,
        )
        sum_asset = next(
            (a for a in assets if "sha256sums" in str(a.get("name") or "").lower()),
            None,
        )
        if not tar_asset:
            raise RuntimeError("当前 Release 未包含 linux-server.tar.gz 更新包")

        latest = {
            "tag_name": tag,
            "version": remote_ver,
            "release_notes": str(dto.get("body") or "")[:4000],
            "asset_name": str(tar_asset.get("name") or ""),
            "asset_url": str(tar_asset.get("browser_download_url") or ""),
            "asset_size": int(tar_asset.get("size") or 0),
            "checksums_url": str(sum_asset.get("browser_download_url") or "") if sum_asset else "",
            "has_newer": compare_semver(remote_ver, cur_ver) > 0,
            "checked_at": int(time.time()),
        }
        msg = f"发现新版本 v{remote_ver}" if latest["has_newer"] else f"已是最新版本 (v{cur_ver})"
        _save_status(state="idle", progress=0, message=msg, latest=latest, last_error="")
        return {"ok": True, "current_version": cur_ver, "latest": latest}
    except Exception as exc:
        err = str(exc)
        _save_status(state="error", progress=0, message=f"检查更新失败: {err}", last_error=err)
        return {"ok": False, "current_version": cur_ver, "error": err}


def _parse_expected_sha256(checksums_text: str, asset_name: str) -> str:
    for line in checksums_text.splitlines():
        parts = line.strip().split()
        if len(parts) >= 2:
            digest = parts[0].strip().lower()
            fname = parts[-1].strip().lstrip("*").replace("./", "")
            if os.path.basename(fname) == asset_name and re.fullmatch(r"[0-9a-f]{64}", digest):
                return digest
    return ""


def _sha256_file(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while True:
            chunk = f.read(65536)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest().lower()


def _download_file(url: str, dst: str, progress_cb=None) -> None:
    if not str(url).startswith("https://"):
        raise ValueError(f"拒绝非 HTTPS 下载地址: {url}")
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    tmp = dst + ".tmp"
    req = urllib.request.Request(url, headers={"User-Agent": f"FramePad-Server/{get_local_version()}"})
    try:
        with urllib.request.urlopen(req, timeout=60.0) as resp:
            total = int(resp.headers.get("Content-Length") or 0)
            copied = 0
            with open(tmp, "wb") as out:
                while True:
                    chunk = resp.read(32768)
                    if not chunk:
                        break
                    out.write(chunk)
                    copied += len(chunk)
                    if total > 0 and progress_cb:
                        progress_cb(min(99, int(copied * 100 / total)))
        os.replace(tmp, dst)
    except Exception:
        if os.path.exists(tmp):
            os.remove(tmp)
        raise


def _safe_extract_tar(tar_path: str, dest_dir: str) -> str:
    os.makedirs(dest_dir, exist_ok=True)
    abs_dest = os.path.abspath(dest_dir)
    with tarfile.open(tar_path, "r:gz") as tf:
        for member in tf.getmembers():
            if member.name.startswith("/") or ".." in member.name.split("/"):
                raise RuntimeError(f"更新包包含非法路径: {member.name}")
            if member.issym() or member.islnk():
                raise RuntimeError(f"更新包包含不允许的链接: {member.name}")
            target = os.path.abspath(os.path.join(abs_dest, member.name))
            if not (target == abs_dest or target.startswith(abs_dest + os.sep)):
                raise RuntimeError(f"更新包路径越界: {member.name}")
        tf.extractall(dest_dir)
    root = os.path.join(dest_dir, "framepad-server")
    if os.path.isdir(root):
        return root
    return dest_dir


def _prune_old_backups(keep: int = 3) -> None:
    if not os.path.isdir(BACKUPS_DIR):
        return
    dirs = sorted(
        (os.path.join(BACKUPS_DIR, d) for d in os.listdir(BACKUPS_DIR) if d.startswith("update-")),
        reverse=True,
    )
    for old in dirs[keep:]:
        shutil.rmtree(old, ignore_errors=True)


def _create_backup(cur_ver: str) -> str:
    ts = time.strftime("%Y%m%d-%H%M%S")
    bak_dir = os.path.join(BACKUPS_DIR, f"update-{cur_ver}-{ts}")
    os.makedirs(bak_dir, exist_ok=True)
    for rel in ("services", "static", "config/shared_config.py", "VERSION", "install.sh", "requirements.txt"):
        src = os.path.join(FRAMEPAD_HOME, rel)
        dst = os.path.join(bak_dir, rel)
        if os.path.isdir(src):
            shutil.copytree(src, dst, ignore=shutil.ignore_patterns("__pycache__", "*.pyc"))
        elif os.path.isfile(src):
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copy2(src, dst)
    _prune_old_backups(keep=3)
    return bak_dir


def _sync_code_from_extracted(src_root: str) -> None:
    """Copy updated code files without touching config.json, devices.json, snapshots, cache, logs, or venv."""
    for rel_dir in ("services", "static", "deploy"):
        src = os.path.join(src_root, rel_dir)
        dst = os.path.join(FRAMEPAD_HOME, rel_dir)
        if not os.path.isdir(src):
            continue
        os.makedirs(dst, exist_ok=True)
        for cur_root, _, files in os.walk(src):
            sub = os.path.relpath(cur_root, src)
            target_dir = dst if sub == "." else os.path.join(dst, sub)
            os.makedirs(target_dir, exist_ok=True)
            for fn in files:
                if fn.endswith(".pyc") or fn == "__pycache__":
                    continue
                shutil.copy2(os.path.join(cur_root, fn), os.path.join(target_dir, fn))

    for rel_file in ("VERSION", "install.sh", "uninstall.sh", "README.md", "requirements.txt", "config/__init__.py", "config/shared_config.py", "config/config.example.json"):
        src = os.path.join(src_root, rel_file)
        dst = os.path.join(FRAMEPAD_HOME, rel_file)
        if os.path.isfile(src):
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            shutil.copy2(src, dst)

    for py in os.listdir(os.path.join(FRAMEPAD_HOME, "services")):
        if py.endswith(".py"):
            os.chmod(os.path.join(FRAMEPAD_HOME, "services", py), 0o755)
    for sh in ("install.sh", "uninstall.sh"):
        p = os.path.join(FRAMEPAD_HOME, sh)
        if os.path.isfile(p):
            os.chmod(p, 0o755)


def apply_update(latest: dict | None = None, restart_admin_async: bool = True) -> dict:
    if not _APPLY_LOCK.acquire(blocking=False):
        return {"ok": False, "error": "已有更新任务正在执行"}
    try:
        cur_ver = get_local_version()
        if latest is None:
            chk = check_latest_release()
            if not chk.get("ok"):
                return chk
            latest = chk["latest"]
        if not latest.get("asset_url") or not latest.get("asset_name"):
            raise RuntimeError("缺少更新包下载地址")
        if not latest.get("checksums_url"):
            raise RuntimeError("Release 缺少 SHA256SUMS.txt，出于安全考虑拒绝自动更新")

        os.makedirs(UPDATES_DIR, exist_ok=True)
        tar_path = os.path.join(UPDATES_DIR, latest["asset_name"])
        extract_dir = os.path.join(UPDATES_DIR, "staging")
        if os.path.isdir(extract_dir):
            shutil.rmtree(extract_dir, ignore_errors=True)

        _save_status(state="downloading", progress=5, message=f"正在下载 {latest['asset_name']}…", latest=latest, last_error="")
        _download_file(
            latest["asset_url"],
            tar_path,
            progress_cb=lambda pct: _save_status(state="downloading", progress=5 + int(pct * 0.65), message=f"下载中 {pct}%…"),
        )

        _save_status(state="verifying", progress=75, message="正在校验 SHA256 完整性…")
        sums_raw = _http_get_bytes(latest["checksums_url"], timeout=15.0).decode("utf-8", errors="replace")
        expected = _parse_expected_sha256(sums_raw, latest["asset_name"])
        if not expected:
            os.remove(tar_path)
            raise RuntimeError(f"SHA256SUMS.txt 中未找到 {latest['asset_name']} 的有效校验值")
        actual = _sha256_file(tar_path)
        if actual != expected:
            os.remove(tar_path)
            raise RuntimeError(f"SHA256 校验失败（期望 {expected[:12]} / 实际 {actual[:12]}），已丢弃更新包")

        _save_status(state="applying", progress=84, message="正在解包并执行语法预检…")
        src_root = _safe_extract_tar(tar_path, extract_dir)

        # Pre-flight syntax checks before touching live files
        py_files = [
            os.path.join(src_root, "config", "shared_config.py"),
            os.path.join(src_root, "services", "admin_server.py"),
            os.path.join(src_root, "services", "photo_server.py"),
            os.path.join(src_root, "services", "nas_snmp_bridge.py"),
            os.path.join(src_root, "services", "device_manager.py"),
        ]
        for pf in py_files:
            if os.path.isfile(pf):
                p = subprocess.run([sys.executable, "-m", "py_compile", pf], capture_output=True, text=True)
                if p.returncode != 0:
                    raise RuntimeError(f"语法预检失败 ({os.path.basename(pf)}): {p.stderr.strip()}")
        updater_py = os.path.join(src_root, "services", "self_updater.py")
        if os.path.isfile(updater_py):
            p = subprocess.run([sys.executable, "-m", "py_compile", updater_py], capture_output=True, text=True)
            if p.returncode != 0:
                raise RuntimeError(f"语法预检失败 (self_updater.py): {p.stderr.strip()}")

        _save_status(state="applying", progress=90, message="正在备份旧版本并替换代码…")
        bak_dir = _create_backup(cur_ver)
        try:
            _sync_code_from_extracted(src_root)
            # Re-render Nginx config safely (admin_server.py rolls back on nginx -t failure)
            env = {**os.environ, "FRAMEPAD_HOME": FRAMEPAD_HOME}
            p_ng = subprocess.run(
                [sys.executable, os.path.join(FRAMEPAD_HOME, "services", "admin_server.py"), "--init-nginx"],
                capture_output=True, text=True, env=env, timeout=25,
            )
            if p_ng.returncode != 0:
                raise RuntimeError(f"Nginx 配置更新失败: {p_ng.stderr.strip() or p_ng.stdout.strip()}")
        except Exception:
            # Roll back backed-up files on failure
            _sync_code_from_extracted(bak_dir)
            raise

        # Restart sibling services right away
        for unit in ("framepad-photo-index.service", "framepad-nas-snmp.service"):
            subprocess.run(["systemctl", "restart", unit], capture_output=True, timeout=20)

        new_ver = latest.get("version") or get_local_version()
        _save_status(
            state="done",
            progress=100,
            message=f"已更新至 v{new_ver}（备份位于 {os.path.basename(bak_dir)}），管理台即将重启…",
            latest={**latest, "has_newer": False},
            last_error="",
        )
        shutil.rmtree(extract_dir, ignore_errors=True)
        if os.path.isfile(tar_path):
            os.remove(tar_path)

        if restart_admin_async:
            os.makedirs(LOGS_DIR, exist_ok=True)
            subprocess.Popen(
                ["sh", "-c", "sleep 1.2; systemctl restart framepad-admin.service"],
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
                start_new_session=True,
            )
        else:
            subprocess.run(["systemctl", "restart", "framepad-admin.service"], capture_output=True, timeout=20)

        return {"ok": True, "old_version": cur_ver, "new_version": new_ver, "backup": bak_dir}
    except Exception as exc:
        err = str(exc)
        _save_status(state="error", progress=0, message=f"更新失败: {err}", last_error=err)
        return {"ok": False, "error": err}
    finally:
        _APPLY_LOCK.release()


def start_apply_background(latest: dict | None = None) -> bool:
    if _APPLY_LOCK.locked():
        return False
    t = threading.Thread(target=apply_update, kwargs={"latest": latest, "restart_admin_async": True}, daemon=True)
    t.start()
    return True


def main() -> None:
    ap = argparse.ArgumentParser(description="FramePad Server 自动更新工具")
    ap.add_argument("--check", action="store_true", help="检查 GitHub 最新版本")
    ap.add_argument("--apply", action="store_true", help="下载、校验并应用更新")
    ap.add_argument("--status", action="store_true", help="打印当前版本与更新状态")
    args = ap.parse_args()

    if args.apply:
        res = apply_update(restart_admin_async=False)
    elif args.check:
        res = check_latest_release()
    else:
        res = get_update_status()
    print(json.dumps(res, ensure_ascii=False, indent=2))
    sys.exit(0 if res.get("ok") else 1)


if __name__ == "__main__":
    main()
