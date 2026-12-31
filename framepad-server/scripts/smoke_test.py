#!/usr/bin/env python3
"""Pre-release smoke tester for FramePad Server (syntax + optional live HTTP checks)."""
from __future__ import annotations

import argparse
import json
import os
import py_compile
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def check_syntax() -> int:
    fails = 0
    for sub in ("config", "services", "deploy/kiosk", "scripts"):
        d = os.path.join(ROOT, sub)
        if not os.path.isdir(d):
            continue
        for cur, _, files in os.walk(d):
            for fn in files:
                if fn.endswith(".py"):
                    p = os.path.join(cur, fn)
                    try:
                        py_compile.compile(p, doraise=True)
                    except Exception as exc:
                        print(f"[FAIL PY] {p}: {exc}")
                        fails += 1
    st = os.path.join(ROOT, "static")
    for fn in os.listdir(st):
        p = os.path.join(st, fn)
        if fn.endswith(".json"):
            try:
                json.load(open(p, encoding="utf-8"))
            except Exception as exc:
                print(f"[FAIL JSON] {p}: {exc}")
                fails += 1
        elif fn.endswith(".js") and shutil.which("node"):
            r = subprocess.run(["node", "--check", p], capture_output=True, text=True)
            if r.returncode != 0:
                print(f"[FAIL JS] {p}: {r.stderr.strip()}")
                fails += 1
        elif fn.endswith(".html") and shutil.which("node"):
            txt = open(p, encoding="utf-8").read()
            for i, sc in enumerate(re.findall(r"<script(?:\s+[^>]*)?>(.*?)</script>", txt, re.S)):
                if not sc.strip():
                    continue
                with tempfile.NamedTemporaryFile("w", suffix=".js", delete=False, encoding="utf-8") as tf:
                    tf.write(sc)
                    tn = tf.name
                try:
                    r = subprocess.run(["node", "--check", tn], capture_output=True, text=True)
                    if r.returncode != 0:
                        print(f"[FAIL HTML-JS] {p}#{i}: {r.stderr.strip()}")
                        fails += 1
                finally:
                    os.unlink(tn)
    print(f"Syntax check done: {fails} failure(s)")
    return fails


def check_live(base: str) -> int:
    base = base.rstrip("/")
    eps = [
        "/display/",
        "/lite/",
        "/upload/",
        "/eink/",
        "/display/devices/",
        "/display/weather",
        "/display/hub/alerts",
        "/display/hub/env-advice",
        "/display/hub/energy/report",
        "/display/hub/energy/bill",
        "/display/hub/auto-rules",
        "/display/hub/appliance-rules",
        "/display/hub/health",
        "/display/hub/smart-health",
        "/display/hub/curator",
        "/display/hub/curator/filter-sets",
        "/display/hub/curator/faces",
        "/display/hub/memories",
        "/display/hub/memories/compare",
        "/display/hub/parcels",
        "/display/hub/commute",
        "/display/hub/entrance",
        "/display/hub/rules/bundle",
        "/display/targets",
        "/display/security/status",
        "/updates/latest",
        "/updates/kiosk-agent",
        "/manifest.json",
        "/sw.js",
        "/api/fleet/overview",
    ]
    fails = 0
    for ep in eps:
        try:
            r = urllib.request.urlopen(base + ep, timeout=8)
            print(f"[OK {r.status}] {ep}")
        except Exception as exc:
            print(f"[FAIL] {ep}: {exc}")
            fails += 1
    print(f"Live check done: {fails} failure(s)")
    return fails


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--live", default="", help="Base URL, e.g. http://10.1.1.31:61209")
    args = ap.parse_args()
    rc = check_syntax()
    if args.live:
        rc += check_live(args.live)
    sys.exit(0 if rc == 0 else 1)


if __name__ == "__main__":
    main()
