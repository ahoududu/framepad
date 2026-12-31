#!/usr/bin/env python3
"""FramePad Smart Hub: event-driven alerts, webhooks, ventilation advice,
energy daily history/anomalies, custom appliance rules, and library health.
"""
from __future__ import annotations

import datetime
import json
import os
import sqlite3
import threading
import time
import urllib.parse
import urllib.request
import uuid

from config.shared_config import BASE_DIR, CACHE_DIR, ensure_config

DB_PATH = os.path.join(os.path.dirname(CACHE_DIR), "framepad_hub.db")
_DB_LOCK = threading.Lock()
_ALERT_LOCK = threading.Lock()
_LAST_FIRED: dict[str, float] = {}
_LAST_ENERGY_SAMPLE = 0.0
_LAST_WASHER_STATE = ""
_AC_ON_SINCE: dict[str, float] = {}
_ACTIVE_DOORBELL: dict | None = None
_ACTIVE_BANNER: list[dict] = []


def _conn() -> sqlite3.Connection:
    os.makedirs(os.path.dirname(DB_PATH), exist_ok=True)
    c = sqlite3.connect(DB_PATH, timeout=10)
    c.row_factory = sqlite3.Row
    c.execute("PRAGMA journal_mode=WAL")
    c.execute(
        """CREATE TABLE IF NOT EXISTS alerts (
            id TEXT PRIMARY KEY,
            kind TEXT NOT NULL,
            level TEXT NOT NULL,
            title TEXT NOT NULL,
            message TEXT NOT NULL,
            source TEXT DEFAULT '',
            created_at INTEGER NOT NULL,
            dismissed INTEGER DEFAULT 0
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS energy_samples (
            ts INTEGER PRIMARY KEY,
            day TEXT NOT NULL,
            hour INTEGER NOT NULL,
            total_power_w REAL NOT NULL,
            sockets_json TEXT NOT NULL
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS appliance_rules (
            id TEXT PRIMARY KEY,
            title TEXT NOT NULL,
            room TEXT DEFAULT '',
            icon TEXT DEFAULT '🔌',
            switch_eid TEXT DEFAULT '',
            power_eid TEXT DEFAULT '',
            temp_eid TEXT DEFAULT '',
            mode_eid TEXT DEFAULT '',
            state_eid TEXT DEFAULT '',
            updated_at INTEGER NOT NULL
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS push_log (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            channel TEXT,
            title TEXT,
            ok INTEGER,
            detail TEXT,
            created_at INTEGER
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS auto_rules (
            id TEXT PRIMARY KEY,
            name TEXT NOT NULL,
            enabled INTEGER DEFAULT 1,
            trigger_kind TEXT NOT NULL,
            entity_id TEXT DEFAULT '',
            threshold REAL DEFAULT 0,
            action_kind TEXT NOT NULL,
            action_target TEXT DEFAULT '',
            action_text TEXT DEFAULT '',
            cooldown_min INTEGER DEFAULT 30,
            last_fired_at INTEGER DEFAULT 0,
            updated_at INTEGER NOT NULL
        )"""
    )
    c.execute(
        """CREATE TABLE IF NOT EXISTS parcels (
            id TEXT PRIMARY KEY,
            carrier TEXT DEFAULT '',
            code TEXT NOT NULL,
            station TEXT DEFAULT '',
            note TEXT DEFAULT '',
            status TEXT DEFAULT 'pending',
            created_at INTEGER NOT NULL,
            picked_at INTEGER DEFAULT 0
        )"""
    )
    c.commit()
    return c


def _send_http_json(url: str, body: dict, timeout: float = 5.0) -> tuple[bool, str]:
    try:
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
        req = urllib.request.Request(url, data=data, headers={"Content-Type": "application/json"}, method="POST")
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return (200 <= r.status < 300), f"HTTP {r.status}"
    except Exception as exc:
        return False, str(exc)[:180]


def dispatch_webhooks(title: str, message: str) -> list[dict]:
    """Push notification to any configured webhook channels (ServerChan/Bark/Telegram/WeCom)."""
    wh = ((ensure_config().get("alerts") or {}).get("webhooks") or {})
    results: list[dict] = []

    sc_key = str(wh.get("serverchan_key") or "").strip()
    if sc_key:
        url = f"https://sctapi.ftqq.com/{urllib.parse.quote(sc_key, safe='')}.send"
        ok, detail = _send_http_json(url, {"title": title, "desp": message})
        results.append({"channel": "serverchan", "ok": ok, "detail": detail})

    bark = str(wh.get("bark_url") or "").strip().rstrip("/")
    if bark.startswith(("http://", "https://")):
        url = f"{bark}/{urllib.parse.quote(title, safe='')}/{urllib.parse.quote(message, safe='')}"
        try:
            with urllib.request.urlopen(url, timeout=5.0) as r:
                results.append({"channel": "bark", "ok": 200 <= r.status < 300, "detail": f"HTTP {r.status}"})
        except Exception as exc:
            results.append({"channel": "bark", "ok": False, "detail": str(exc)[:180]})

    tg_tok = str(wh.get("telegram_bot_token") or "").strip()
    tg_chat = str(wh.get("telegram_chat_id") or "").strip()
    if tg_tok and tg_chat:
        url = f"https://api.telegram.org/bot{tg_tok}/sendMessage"
        ok, detail = _send_http_json(url, {"chat_id": tg_chat, "text": f"{title}\n{message}"})
        results.append({"channel": "telegram", "ok": ok, "detail": detail})

    wecom = str(wh.get("wecom_webhook") or "").strip()
    if wecom.startswith("https://"):
        ok, detail = _send_http_json(wecom, {"msgtype": "text", "text": {"content": f"{title}\n{message}"}})
        results.append({"channel": "wecom", "ok": ok, "detail": detail})

    if results:
        now = int(time.time())
        with _DB_LOCK:
            c = _conn()
            for r in results:
                c.execute(
                    "INSERT INTO push_log (channel, title, ok, detail, created_at) VALUES (?, ?, ?, ?, ?)",
                    (r["channel"], title[:80], 1 if r["ok"] else 0, r["detail"], now),
                )
            c.execute("DELETE FROM push_log WHERE id < (SELECT MAX(id) - 100 FROM push_log)")
            c.commit()
            c.close()
    return results


def _speak_alert(text: str) -> None:
    al = (ensure_config().get("alerts") or {})
    if not al.get("speak_enabled"):
        return
    eid = str(al.get("speaker_entity_id") or "").strip()
    if not eid:
        return
    try:
        from services import display_hub as dh
        dh.haos_speak(eid, text)
    except Exception:
        pass


def emit_alert(
    key: str,
    kind: str,
    level: str,
    title: str,
    message: str,
    source: str = "",
    push: bool = True,
    speak: bool = False,
    cooldown_sec: int | None = None,
) -> dict | None:
    al_cfg = (ensure_config().get("alerts") or {})
    cd = int(cooldown_sec if cooldown_sec is not None else max(60, int(al_cfg.get("cooldown_min", 20) or 20) * 60))
    now = time.time()
    with _ALERT_LOCK:
        if now - _LAST_FIRED.get(key, 0.0) < cd:
            return None
        _LAST_FIRED[key] = now
    aid = uuid.uuid4().hex[:12]
    rec = {
        "id": aid,
        "kind": kind,
        "level": level,
        "title": title,
        "message": message,
        "source": source,
        "created_at": int(now),
        "dismissed": 0,
    }
    with _DB_LOCK:
        c = _conn()
        c.execute(
            "INSERT INTO alerts (id, kind, level, title, message, source, created_at, dismissed) VALUES (?, ?, ?, ?, ?, ?, ?, 0)",
            (aid, kind, level, title, message, source, int(now)),
        )
        c.execute("DELETE FROM alerts WHERE created_at < ?", (int(now) - 14 * 86400,))
        c.commit()
        c.close()
    if push:
        threading.Thread(target=dispatch_webhooks, args=(title, message), daemon=True).start()
    if speak:
        threading.Thread(target=_speak_alert, args=(f"{title}。{message}",), daemon=True).start()
    return rec


def list_alerts(limit: int = 30, include_dismissed: bool = False) -> dict:
    with _DB_LOCK:
        c = _conn()
        if include_dismissed:
            rows = c.execute("SELECT * FROM alerts ORDER BY created_at DESC LIMIT ?", (max(1, min(100, limit)),)).fetchall()
        else:
            rows = c.execute(
                "SELECT * FROM alerts WHERE dismissed = 0 ORDER BY created_at DESC LIMIT ?",
                (max(1, min(100, limit)),),
            ).fetchall()
        c.close()
    items = [dict(r) for r in rows]
    db_active = _ACTIVE_DOORBELL if (_ACTIVE_DOORBELL and _ACTIVE_DOORBELL.get("expires_at", 0) > time.time()) else None
    return {"ok": True, "alerts": items, "doorbell": db_active}


def dismiss_alert(alert_id: str) -> dict:
    global _ACTIVE_DOORBELL
    if alert_id == "doorbell":
        _ACTIVE_DOORBELL = None
        return {"ok": True}
    with _DB_LOCK:
        c = _conn()
        if alert_id == "all":
            c.execute("UPDATE alerts SET dismissed = 1")
            _ACTIVE_DOORBELL = None
        else:
            c.execute("UPDATE alerts SET dismissed = 1 WHERE id = ?", (str(alert_id or ""),))
        c.commit()
        c.close()
    return {"ok": True}


def trigger_doorbell(camera_entity_id: str = "", title: str = "门铃/门口动态抓拍", duration_sec: int = 30) -> dict:
    global _ACTIVE_DOORBELL
    al_cfg = (ensure_config().get("alerts") or {})
    cam_eid = str(camera_entity_id or al_cfg.get("doorbell_camera_entity_id") or "").strip()
    now = time.time()
    _ACTIVE_DOORBELL = {
        "title": title,
        "camera_entity_id": cam_eid,
        "snapshot_url": f"/display/hub/haos/camera?entity_id={urllib.parse.quote(cam_eid)}" if cam_eid else "",
        "triggered_at": int(now),
        "expires_at": int(now + max(10, min(120, duration_sec))),
    }
    emit_alert("doorbell", "doorbell", "warn", title, "门口触发动态提醒，已弹窗展示 30 秒监控画面", source=cam_eid, push=True, speak=True, cooldown_sec=30)
    if cam_eid:
        def _save_snap():
            try:
                from services import display_hub as _dh, vision_and_ops_hub as _vo
                res_cam = _dh.get_camera_snapshot(cam_eid)
                if res_cam and res_cam[0]:
                    _vo.record_doorbell_snapshot(res_cam[0], title=title, source=cam_eid)
            except Exception:
                pass
        threading.Thread(target=_save_snap, daemon=True).start()
    return {"ok": True, "doorbell": _ACTIVE_DOORBELL}


def record_energy_sample(energy_payload: dict, force: bool = False) -> None:
    global _LAST_ENERGY_SAMPLE
    now = time.time()
    if not force and now - _LAST_ENERGY_SAMPLE < 300.0:
        return
    if not isinstance(energy_payload, dict) or not energy_payload.get("ok"):
        return
    _LAST_ENERGY_SAMPLE = now
    dt = datetime.datetime.fromtimestamp(now)
    socks = [
        {"id": s.get("entity_id"), "name": s.get("name"), "w": float(s.get("power_w") or 0.0)}
        for s in (energy_payload.get("sockets") or [])
        if not s.get("is_excluded")
    ]
    with _DB_LOCK:
        c = _conn()
        c.execute(
            "INSERT OR REPLACE INTO energy_samples (ts, day, hour, total_power_w, sockets_json) VALUES (?, ?, ?, ?, ?)",
            (int(now), dt.strftime("%Y-%m-%d"), dt.hour, float(energy_payload.get("total_power_w") or 0.0), json.dumps(socks, ensure_ascii=False)),
        )
        c.execute("DELETE FROM energy_samples WHERE ts < ?", (int(now) - 65 * 86400,))
        c.commit()
        c.close()


def get_energy_report(energy_now: dict | None = None) -> dict:
    """Compute daily/monthly energy trends, peak hours, standby vampire ranking, and anomalies."""
    if energy_now:
        record_energy_sample(energy_now, force=False)
    with _DB_LOCK:
        c = _conn()
        rows = c.execute(
            "SELECT ts, day, hour, total_power_w, sockets_json FROM energy_samples ORDER BY ts DESC LIMIT 2000"
        ).fetchall()
        c.close()

    daily_map: dict[str, list[float]] = {}
    hourly_map: dict[int, list[float]] = {h: [] for h in range(24)}
    standby_acc: dict[str, dict] = {}
    for r in rows:
        pw = float(r["total_power_w"] or 0.0)
        daily_map.setdefault(r["day"], []).append(pw)
        hourly_map[int(r["hour"])].append(pw)
        try:
            socks = json.loads(r["sockets_json"] or "[]")
        except Exception:
            socks = []
        for s in socks:
            w = float(s.get("w") or 0.0)
            name = str(s.get("name") or s.get("id") or "")
            if not name:
                continue
            item = standby_acc.setdefault(name, {"name": name, "sum_w": 0.0, "cnt": 0, "max_w": 0.0, "low_cnt": 0})
            item["sum_w"] += w
            item["cnt"] += 1
            item["max_w"] = max(item["max_w"], w)
            if 0.5 <= w <= 25.0:
                item["low_cnt"] += 1

    # Estimate kWh from mean W * 24 / 1000
    daily = []
    for day in sorted(daily_map.keys())[-14:]:
        vals = daily_map[day]
        avg_w = sum(vals) / max(1, len(vals))
        est_kwh = round(avg_w * 24.0 / 1000.0, 2)
        daily.append({"day": day, "avg_w": round(avg_w, 1), "max_w": round(max(vals), 1), "est_kwh": est_kwh})

    hourly = [
        {"hour": h, "avg_w": round(sum(v) / len(v), 1) if v else 0.0}
        for h, v in sorted(hourly_map.items())
    ]
    peak_hour = max(hourly, key=lambda x: x["avg_w"]) if rows else {"hour": 0, "avg_w": 0.0}

    # Standby vampire ranking (always-on low-power devices; filter out spiky high-load appliances)
    vampires = []
    for info in standby_acc.values():
        cnt = max(1, info["cnt"])
        avg = info["sum_w"] / cnt
        low_ratio = info["low_cnt"] / cnt
        if 0.5 <= avg <= 45.0 and info["max_w"] <= 200.0 and low_ratio >= 0.5:
            vampires.append({
                "name": info["name"],
                "avg_w": round(avg, 1),
                "max_w": round(info["max_w"], 1),
                "est_month_kwh": round(avg * 720.0 / 1000.0, 1),
            })
    vampires.sort(key=lambda x: x["avg_w"], reverse=True)

    anomalies = []
    al_cfg = (ensure_config().get("alerts") or {})
    hi_w = float(al_cfg.get("high_power_warn_w", 3200) or 3200)
    if energy_now:
        cur_w = float(energy_now.get("total_power_w") or 0.0)
        if cur_w >= hi_w:
            anomalies.append(f"当前全屋总功率 {cur_w:.0f}W 超过告警阈值 {hi_w:.0f}W")
        for s in (energy_now.get("sockets") or []):
            if not s.get("is_excluded") and float(s.get("power_w") or 0.0) >= 2200:
                anomalies.append(f"「{s.get('name')}」持续高负载：{s.get('power_w')}W")

    return {
        "ok": True,
        "sample_count": len(rows),
        "daily": daily,
        "hourly": hourly,
        "peak_hour": peak_hour,
        "standby_ranking": vampires[:8],
        "anomalies": anomalies,
    }


def evaluate_environment_advice(weather: dict | None, haos: dict | None = None) -> dict:
    w = weather or {}
    in_t = w.get("indoor_temp")
    in_h = w.get("indoor_humidity")
    out_t = w.get("outdoor_temp") if w.get("outdoor_temp") is not None else w.get("temperature")
    aqi = w.get("aqi")
    tips: list[dict] = []

    if aqi is not None:
        try:
            a = float(aqi)
            if a >= 150:
                tips.append({"level": "bad", "text": f"室外重度污染 (AQI {int(a)})，请关闭门窗并开启空气净化"})
            elif a >= 100:
                tips.append({"level": "warn", "text": f"室外轻度雾霾 (AQI {int(a)})，建议减少开窗通风"})
            elif a <= 50 and out_t is not None and 16 <= float(out_t) <= 27:
                tips.append({"level": "ok", "text": f"空气优 (AQI {int(a)}) 且室外 {out_t}°C，适宜开窗通风"})
        except Exception:
            pass
    if in_h is not None:
        try:
            h = float(in_h)
            if h < 35:
                tips.append({"level": "warn", "text": f"室内偏干燥 ({round(h)}%)，建议开启加湿或注意补水"})
            elif h > 72:
                tips.append({"level": "warn", "text": f"室内湿度较高 ({round(h)}%)，建议除湿或通风"})
        except Exception:
            pass
    if in_t is not None and out_t is not None:
        try:
            diff = float(in_t) - float(out_t)
            if diff >= 15:
                tips.append({"level": "info", "text": f"室内外温差 {diff:.1f}°C，出门注意添衣保暖"})
        except Exception:
            pass
    if not tips:
        tips.append({"level": "ok", "text": "当前室内外环境舒适"})
    return {"ok": True, "tips": tips, "summary": tips[0]["text"]}


def run_alert_checks(haos: dict | None, energy: dict | None, pve: dict | None, nas: dict | None, weather: dict | None) -> list[dict]:
    """Run proactive alert checks safely without blocking callers."""
    global _LAST_WASHER_STATE
    al_cfg = (ensure_config().get("alerts") or {})
    if not al_cfg.get("enabled", True):
        return []
    fired: list[dict] = []

    if energy:
        record_energy_sample(energy)
        tot_w = float(energy.get("total_power_w") or 0.0)
        hi_w = float(al_cfg.get("high_power_warn_w", 3200) or 3200)
        if tot_w >= hi_w:
            r = emit_alert("high_power", "energy", "warn", "全屋功耗偏高", f"当前实时功率 {tot_w:.0f}W（阈值 {hi_w:.0f}W）", source="energy", speak=False)
            if r:
                fired.append(r)

    if haos:
        det = haos.get("details") or {}
        ws = det.get("washer") or {}
        cur_ws = str(ws.get("state") or "").lower()
        if _LAST_WASHER_STATE in ("running", "wash", "washing", "on") and cur_ws in ("off", "idle", "finished", "standby"):
            r = emit_alert("washer_done", "appliance", "info", "洗衣机已完成洗涤", "请记得及时晾晒衣物", source="washer", speak=True, cooldown_sec=300)
            if r:
                fired.append(r)
        if cur_ws:
            _LAST_WASHER_STATE = cur_ws

        ac_hours_warn = float(al_cfg.get("ac_on_hours_warn", 3.0) or 3.0)
        now = time.time()
        for cl in (haos.get("climates") or []):
            eid = str(cl.get("entity_id") or "")
            st = str(cl.get("state") or "").lower()
            if st not in ("off", "unavailable", "unknown", ""):
                _AC_ON_SINCE.setdefault(eid, now)
                dur_h = (now - _AC_ON_SINCE[eid]) / 3600.0
                if dur_h >= ac_hours_warn:
                    r = emit_alert(f"ac_long:{eid}", "energy", "warn", f"{cl.get('name')} 已持续开启", f"已连续运行 {dur_h:.1f} 小时，如无人请及时关闭", source=eid, cooldown_sec=3600)
                    if r:
                        fired.append(r)
            else:
                _AC_ON_SINCE.pop(eid, None)

    if pve:
        for n in (pve.get("nodes") or []):
            if not n.get("online", True):
                r = emit_alert(f"pve_down:{n.get('node')}", "infra", "bad", f"PVE 节点离线: {n.get('node')}", "请检查宿主机电源与网络状态", source="pve", speak=True)
                if r:
                    fired.append(r)

    if nas:
        disk_warn = float(al_cfg.get("disk_temp_warn_c", 55) or 55)
        cpu_warn = float(al_cfg.get("cpu_temp_warn_c", 75) or 75)
        u_warn = float(al_cfg.get("disk_usage_warn_pct", 88) or 88)
        for s in (nas.get("sensors") or []):
            lbl = str(s.get("label") or "")
            lbl_low = lbl.lower()
            v = float(s.get("value") or 0.0)
            is_cpu_or_sys = any(k in lbl_low for k in ("cpu", "soc", "core", "package", "acpi", "system", "sys", "主板", "系统", "处理器"))
            is_disk = any(k in lbl_low for k in ("disk", "hdd", "ssd", "nvme", "drive", "硬盘", "磁盘"))
            use_disk = is_disk and not is_cpu_or_sys
            t_warn = disk_warn if use_disk else cpu_warn
            if v >= t_warn:
                kind_lbl = "硬盘" if use_disk else "CPU/系统"
                r = emit_alert(f"nas_temp:{lbl}", "infra", "warn", f"NAS {kind_lbl}温度偏高: {lbl}", f"当前 {v:.1f}°C（阈值 {t_warn:.0f}°C）", source="nas")
                if r:
                    fired.append(r)
        for dk in (nas.get("disks") or []):
            pct = float(dk.get("percent") or 0.0)
            if pct >= u_warn:
                r = emit_alert(f"nas_disk:{dk.get('mnt')}", "infra", "warn", f"NAS 磁盘空间紧张: {dk.get('mnt')}", f"已用 {pct:.1f}%（阈值 {u_warn:.0f}%）", source="nas")
                if r:
                    fired.append(r)

    if weather:
        for al in (weather.get("alerts") or []):
            r = emit_alert(f"wx:{al[:24]}", "weather", "warn", "气象预警", str(al), source="weather", speak=True, cooldown_sec=3600)
            if r:
                fired.append(r)

    try:
        fired.extend(evaluate_auto_rules(haos, energy, weather, nas))
    except Exception:
        pass
    return fired


# ===== Lightweight IF -> THEN Automation Rules Engine =====
def list_auto_rules() -> list[dict]:
    with _DB_LOCK:
        c = _conn()
        rows = c.execute("SELECT * FROM auto_rules ORDER BY updated_at DESC").fetchall()
        c.close()
    return [dict(r) for r in rows]


def save_auto_rule(body: dict) -> dict:
    name = str(body.get("name") or "").strip()[:60]
    tk = str(body.get("trigger_kind") or "").strip()
    ak = str(body.get("action_kind") or "").strip()
    if not name or tk not in ("power_below", "power_above", "temp_above", "temp_below", "aqi_above", "time_daily", "state_is"):
        return {"ok": False, "error": "规则名称或触发类型无效"}
    if ak not in ("alert_banner", "speak", "webhook", "haos_turn_off", "haos_turn_on", "kiosk_screen_off", "kiosk_screen_on"):
        return {"ok": False, "error": "执行动作无效"}
    rid = str(body.get("id") or "").strip() or uuid.uuid4().hex[:10]
    now = int(time.time())
    with _DB_LOCK:
        c = _conn()
        old = c.execute("SELECT last_fired_at FROM auto_rules WHERE id = ?", (rid,)).fetchone()
        prev_fired = int(old[0]) if old else 0
        c.execute(
            """INSERT OR REPLACE INTO auto_rules
               (id, name, enabled, trigger_kind, entity_id, threshold, action_kind, action_target, action_text, cooldown_min, last_fired_at, updated_at)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            (
                rid, name, 1 if body.get("enabled", True) else 0, tk,
                str(body.get("entity_id") or "").strip()[:120],
                float(body.get("threshold") or 0), ak,
                str(body.get("action_target") or "").strip()[:120],
                str(body.get("action_text") or "").strip()[:200],
                max(1, min(1440, int(body.get("cooldown_min") or 30))), prev_fired, now,
            ),
        )
        c.commit()
        c.close()
    return {"ok": True, "id": rid, "rules": list_auto_rules()}


def delete_auto_rule(rule_id: str) -> dict:
    with _DB_LOCK:
        c = _conn()
        c.execute("DELETE FROM auto_rules WHERE id = ?", (str(rule_id or ""),))
        c.commit()
        c.close()
    return {"ok": True, "rules": list_auto_rules()}


def evaluate_auto_rules(haos: dict | None, energy: dict | None, weather: dict | None, nas: dict | None) -> list[dict]:
    rules = [r for r in list_auto_rules() if r.get("enabled")]
    if not rules:
        return []
    now = int(time.time())
    cur_hm = datetime.datetime.now().strftime("%H:%M")
    socks = {s.get("entity_id"): float(s.get("power_w") or 0) for s in ((energy or {}).get("sockets") or [])}
    out = []
    for r in rules:
        if now - int(r.get("last_fired_at") or 0) < int(r.get("cooldown_min") or 30) * 60:
            continue
        tk = r["trigger_kind"]
        th = float(r.get("threshold") or 0)
        eid = r.get("entity_id") or ""
        hit = False
        if tk == "power_below" and eid in socks:
            hit = socks[eid] < th
        elif tk == "power_above":
            pv = socks.get(eid, float((energy or {}).get("total_power_w") or 0))
            hit = pv > th
        elif tk == "temp_above" and weather and weather.get("indoor_temp") is not None:
            hit = float(weather["indoor_temp"]) > th
        elif tk == "temp_below" and weather and weather.get("indoor_temp") is not None:
            hit = float(weather["indoor_temp"]) < th
        elif tk == "aqi_above" and weather and weather.get("aqi") is not None:
            hit = float(weather["aqi"]) > th
        elif tk == "state_is" and haos and eid:
            all_ents = [
                *(haos.get("lights") or []),
                *(haos.get("switches") or []),
                *(haos.get("climates") or []),
                *(haos.get("fans") or []),
            ]
            match_ent = next((x for x in all_ents if x.get("entity_id") == eid), None)
            if match_ent:
                cur_st = str(match_ent.get("state") or "").lower()
                want_st = str(r.get("action_text") if th == -1 else ("on" if th >= 1 else "off")).lower()
                hit = (cur_st == want_st) or (str(r.get("trigger_value") or "").lower() == cur_st if r.get("trigger_value") else False)
        elif tk == "time_daily":
            hh = int(th) // 100
            mm = int(th) % 100
            hit = cur_hm == f"{hh:02d}:{mm:02d}"
        if not hit:
            continue
        with _DB_LOCK:
            c = _conn()
            c.execute("UPDATE auto_rules SET last_fired_at = ? WHERE id = ?", (now, r["id"]))
            c.commit()
            c.close()
        ak = r["action_kind"]
        msg = r.get("action_text") or f"自动化规则「{r['name']}」已触发"
        if ak == "alert_banner":
            a = emit_alert(f"rule:{r['id']}", "automation", "info", r["name"], msg, push=False, speak=False, cooldown_sec=60)
            if a:
                out.append(a)
        elif ak == "speak":
            _speak_alert(msg)
        elif ak == "webhook":
            threading.Thread(target=dispatch_webhooks, args=(r["name"], msg), daemon=True).start()
        elif ak in ("haos_turn_on", "haos_turn_off") and r.get("action_target"):
            from services import display_hub as dh
            tgt = r["action_target"]
            dom = tgt.split(".", 1)[0]
            dh.call_haos_service(dom, "turn_on" if ak == "haos_turn_on" else "turn_off", tgt, {})
        elif ak in ("kiosk_screen_on", "kiosk_screen_off"):
            cmd = "screen_on" if ak == "kiosk_screen_on" else "screen_off"
            cpath = os.path.join(CACHE_DIR, "display_clients.json")
            if os.path.isfile(cpath):
                dc = json.load(open(cpath, "r", encoding="utf-8")) or {}
                tgts = [r["action_target"]] if r.get("action_target") in dc else list(dc.keys())
                for cid in tgts:
                    q = list((dc[cid] or {}).get("pending_commands") or [])[-9:]
                    q.append({"id": str(now), "cmd": cmd, "at": now})
                    dc[cid]["pending_commands"] = q
                json.dump(dc, open(cpath, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    return out


# ===== Utility Bill Forecast & SMART Disk Health & Off-site Backup =====
def get_utility_bill_forecast(energy: dict | None = None, haos: dict | None = None) -> dict:
    en = energy or {}
    sg = en.get("grid") or en.get("state_grid") or {}
    now = datetime.date.today()
    import calendar
    dim = calendar.monthrange(now.year, now.month)[1]
    dom = max(1, now.day)
    month_kwh = float(en.get("month_kwh") or sg.get("month_kwh") or 0)
    month_cost = float(en.get("est_month_cost") or sg.get("month_cost") or 0)
    if not month_cost and month_kwh:
        month_cost = round(month_kwh * 0.5283, 2)
    # Guard against un-reset previous-month reading on the 1st/2nd of the month (e.g. Jan 1 still showing Dec's 560 kWh)
    if dom <= 2 and month_kwh > 150:
        proj_kwh = round(month_kwh, 1)
        proj_cost = round(month_cost, 2)
    else:
        proj_kwh = round(month_kwh * dim / dom, 1) if month_kwh else 0.0
        proj_cost = round(month_cost * dim / dom, 2) if month_cost else 0.0
    ht = ((haos or {}).get("details") or {}).get("heater") or {}
    return {
        "ok": True,
        "month": now.strftime("%Y-%m"),
        "days_elapsed": dom,
        "days_in_month": dim,
        "month_kwh": month_kwh,
        "month_cost": month_cost,
        "projected_kwh": proj_kwh,
        "projected_cost": proj_cost,
        "tier": sg.get("tier") or "",
        "peak_cost": sg.get("peak_cost"),
        "valley_cost": sg.get("valley_cost"),
        "gas_total": ht.get("total_gas") or "",
        "water_total": ht.get("total_water") or "",
    }


def get_smart_health() -> dict:
    import shutil, subprocess
    if not shutil.which("smartctl"):
        return {
            "ok": True,
            "smartctl_installed": False,
            "disks": [],
            "note": "未安装 smartmontools，当前使用 NAS SNMP 温度与容量监控。安装后自动读取通电小时/坏道指标。",
        }
    disks = []
    try:
        p = subprocess.run(["smartctl", "--scan"], capture_output=True, text=True, timeout=5)
        for line in (p.stdout or "").splitlines():
            dev = line.split()[0] if line.strip() else ""
            if not dev.startswith("/dev/"):
                continue
            r = subprocess.run(["smartctl", "-H", "-j", dev], capture_output=True, text=True, timeout=8)
            try:
                jd = json.loads(r.stdout)
                passed = (jd.get("smart_status") or {}).get("passed")
                temp = (jd.get("temperature") or {}).get("current")
                poh = (jd.get("power_on_time") or {}).get("hours")
                disks.append({"device": dev, "passed": passed, "temp_c": temp, "power_on_hours": poh})
            except Exception:
                disks.append({"device": dev, "passed": None})
    except Exception as exc:
        return {"ok": False, "smartctl_installed": True, "error": str(exc), "disks": []}
    return {"ok": True, "smartctl_installed": True, "disks": disks}


def sync_backups_offsite() -> dict:
    """Optional off-site backup sync hook (rclone remote configured in config.json backup.rclone_remote)."""
    import shutil, subprocess
    bk_cfg = (ensure_config().get("backup") or {})
    remote = str(bk_cfg.get("rclone_remote") or "").strip()
    if not remote:
        try:
            from services import vision_and_ops_hub as _vo
            res = _vo.run_offsite_backup_sync()
            if res.get("configured", True) or res.get("ok"):
                return res
        except Exception:
            pass
        return {"ok": False, "configured": False, "error": "未配置 backup.rclone_remote 或 offsite_backup.target（示例：gdrive:framepad-backups 或 /mnt/nas-backup）"}
    if not shutil.which("rclone"):
        return {"ok": False, "configured": True, "error": "服务端未安装 rclone"}
    src = os.path.join(BASE_DIR, "backups")
    p = subprocess.run(["rclone", "copy", src, remote, "--include", "data-*/**"], capture_output=True, text=True, timeout=120)
    return {"ok": p.returncode == 0, "configured": True, "remote": remote, "detail": (p.stdout or p.stderr)[-300:]}


# ===== Entrance Dashboard: Parcels CRUD + AMap Commute Traffic =====
_COMMUTE_CACHE: dict = {"at": 0.0, "data": None}


def list_parcels(include_picked: bool = False) -> dict:
    with _DB_LOCK:
        c = _conn()
        if include_picked:
            rows = c.execute("SELECT * FROM parcels ORDER BY status ASC, created_at DESC LIMIT 60").fetchall()
        else:
            rows = c.execute("SELECT * FROM parcels WHERE status = 'pending' ORDER BY created_at DESC LIMIT 40").fetchall()
        c.close()
    items = [dict(r) for r in rows]
    return {"ok": True, "pending_count": len([x for x in items if x.get("status") == "pending"]), "parcels": items}


def save_parcel(body: dict) -> dict:
    code = str(body.get("code") or "").strip()[:40]
    if not code:
        return {"ok": False, "error": "取件码不能为空"}
    pid = str(body.get("id") or "").strip() or uuid.uuid4().hex[:10]
    now = int(time.time())
    with _DB_LOCK:
        c = _conn()
        c.execute(
            """INSERT OR REPLACE INTO parcels (id, carrier, code, station, note, status, created_at, picked_at)
               VALUES (?, ?, ?, ?, ?, 'pending', ?, 0)""",
            (
                pid,
                str(body.get("carrier") or "快递").strip()[:24],
                code,
                str(body.get("station") or "驿站").strip()[:48],
                str(body.get("note") or "").strip()[:80],
                now,
            ),
        )
        c.commit()
        c.close()
    return {"ok": True, "id": pid, **list_parcels(include_picked=True)}


def pick_parcel(parcel_id: str) -> dict:
    with _DB_LOCK:
        c = _conn()
        c.execute("UPDATE parcels SET status = 'picked', picked_at = ? WHERE id = ?", (int(time.time()), str(parcel_id or "")))
        c.commit()
        c.close()
    return {"ok": True, **list_parcels(include_picked=True)}


def delete_parcel(parcel_id: str) -> dict:
    with _DB_LOCK:
        c = _conn()
        c.execute("DELETE FROM parcels WHERE id = ?", (str(parcel_id or ""),))
        c.commit()
        c.close()
    return {"ok": True, **list_parcels(include_picked=True)}


def get_commute_status(weather: dict | None = None, force: bool = False) -> dict:
    ent = (ensure_config().get("entrance") or {})
    key = str(ent.get("amap_key") or "").strip()
    orig = str(ent.get("origin_lnglat") or "").strip()
    dest = str(ent.get("dest_lnglat") or "").strip()
    o_lbl = str(ent.get("origin_label") or "家").strip()
    d_lbl = str(ent.get("dest_label") or "公司").strip()

    wx = weather or {}
    dep_tips = []
    if wx.get("aqi") is not None:
        try:
            a = float(wx["aqi"])
            if a >= 100:
                dep_tips.append(f"AQI {int(a)} 建议戴口罩")
        except Exception:
            pass
    if wx.get("minutely") and ("雨" in str(wx["minutely"]) and "不会" not in str(wx["minutely"])):
        dep_tips.append(str(wx["minutely"]))
    elif wx.get("condition") and "雨" in str(wx["condition"]):
        dep_tips.append("有雨请带伞")
    if wx.get("temperature") is not None:
        try:
            t = float(wx["temperature"])
            if t <= 5:
                dep_tips.append(f"室外仅 {t:.0f}°C 注意保暖")
        except Exception:
            pass

    if not (key and orig and dest):
        return {
            "ok": True,
            "configured": False,
            "origin_label": o_lbl,
            "dest_label": d_lbl,
            "departure_tips": dep_tips,
            "summary": " · ".join(dep_tips) if dep_tips else "配置高德 Key 与起终点后可显示实时通勤路况",
        }

    now = time.time()
    if not force and _COMMUTE_CACHE["data"] and now - _COMMUTE_CACHE["at"] < 600:
        return _COMMUTE_CACHE["data"]

    try:
        url = (
            "https://restapi.amap.com/v3/direction/driving?"
            + urllib.parse.urlencode({"key": key, "origin": orig, "destination": dest, "extensions": "base"})
        )
        raw = json.loads(urllib.request.urlopen(url, timeout=6.0).read().decode("utf-8"))
        paths = ((raw.get("route") or {}).get("paths") or [])
        if raw.get("status") != "1" or not paths:
            raise RuntimeError(raw.get("info") or "AMap 返回为空")
        p0 = paths[0]
        dur_min = round(int(p0.get("duration") or 0) / 60.0)
        dist_km = round(int(p0.get("distance") or 0) / 1000.0, 1)
        lights = int(p0.get("traffic_lights") or 0)
        res = {
            "ok": True,
            "configured": True,
            "origin_label": o_lbl,
            "dest_label": d_lbl,
            "duration_min": dur_min,
            "distance_km": dist_km,
            "traffic_lights": lights,
            "departure_tips": dep_tips,
            "summary": f"{o_lbl} → {d_lbl} 驾车约 {dur_min} 分钟（{dist_km} km · {lights} 个红绿灯）",
            "updated_at": int(now),
        }
        _COMMUTE_CACHE["at"] = now
        _COMMUTE_CACHE["data"] = res
        return res
    except Exception as exc:
        return {
            "ok": True,
            "configured": True,
            "error": str(exc)[:120],
            "origin_label": o_lbl,
            "dest_label": d_lbl,
            "departure_tips": dep_tips,
            "summary": f"路况查询暂不可用（{str(exc)[:40]}）",
        }


def get_entrance_summary(weather: dict | None = None) -> dict:
    return {
        "ok": True,
        "commute": get_commute_status(weather),
        "parcels": list_parcels(include_picked=False),
    }


# ===== Bidirectional Shared Rules Bundle (Web <-> Android Sync) =====
def get_shared_rules_bundle() -> dict:
    ap_rules = list_appliance_rules()
    au_rules = list_auto_rules()
    # Provide Android ApplianceAutomationRule-compatible mapping for auto_rules too
    android_compat = []
    for r in au_rules:
        tk = r.get("trigger_kind") or ""
        t_map = {
            "power_below": "numeric_lte",
            "power_above": "numeric_gte",
            "temp_above": "numeric_gte",
            "temp_below": "numeric_lte",
            "aqi_above": "numeric_gte",
            "time_daily": "timer_countdown",
            "state_is": "state_match",
        }
        a_map = {
            "haos_turn_off": "turn_off",
            "haos_turn_on": "turn_on",
            "alert_banner": "notify_only",
            "speak": "notify_only",
            "webhook": "notify_only",
        }
        android_compat.append({
            "id": f"web_{r['id']}",
            "category": "custom",
            "title": r["name"],
            "triggerType": t_map.get(tk, "state_match"),
            "watchEntityId": r.get("entity_id") or "",
            "triggerValue": str(r.get("threshold") or ""),
            "actionEntityId": r.get("action_target") or "",
            "actionCommand": a_map.get(r.get("action_kind") or "", "notify_only"),
            "speakText": r.get("action_text") or r["name"],
            "enabled": bool(r.get("enabled", 1)),
            "oneShot": False,
            "createdAtMs": int(r.get("updated_at") or 0) * 1000,
        })
    return {
        "ok": True,
        "appliance_rules": ap_rules,
        "auto_rules": au_rules,
        "android_rules": android_compat,
        "updated_at": int(time.time()),
    }


def sync_shared_rules_from_android(body: dict) -> dict:
    """Merge Android ApplianceAutomationRule list into server auto_rules (LWW by id/updated_at)."""
    incoming = body.get("android_rules") or []
    if isinstance(incoming, str):
        try:
            incoming = json.loads(incoming)
        except Exception:
            incoming = []
    merged_cnt = 0
    for ar in (incoming if isinstance(incoming, list) else []):
        if not isinstance(ar, dict):
            continue
        rid = str(ar.get("id") or "").strip()
        title = str(ar.get("title") or "").strip()[:60]
        if not rid or not title:
            continue
        if rid.startswith("web_"):
            rid = rid[4:]
        tt = str(ar.get("triggerType") or "state_match")
        t_rev = {
            "numeric_lte": "power_below",
            "numeric_gte": "power_above",
            "timer_countdown": "time_daily",
            "state_match": "state_is",
            "state_become_idle": "power_below",
        }
        ac = str(ar.get("actionCommand") or "notify_only")
        a_rev = {"turn_off": "haos_turn_off", "turn_on": "haos_turn_on", "notify_only": "speak"}
        try:
            th = float(ar.get("triggerValue") or 0)
        except Exception:
            th = 0.0
        save_auto_rule({
            "id": rid,
            "name": title,
            "enabled": bool(ar.get("enabled", True)),
            "trigger_kind": t_rev.get(tt, "state_is"),
            "entity_id": str(ar.get("watchEntityId") or ""),
            "threshold": th,
            "action_kind": a_rev.get(ac, "alert_banner"),
            "action_target": str(ar.get("actionEntityId") or ""),
            "action_text": str(ar.get("speakText") or ""),
        })
        merged_cnt += 1
    bundle = get_shared_rules_bundle()
    bundle["merged_from_android"] = merged_cnt
    return bundle


# ===== Custom Appliance Rules CRUD (Web EditApplianceRuleDialog parity) =====
def list_appliance_rules() -> list[dict]:
    with _DB_LOCK:
        c = _conn()
        rows = c.execute("SELECT * FROM appliance_rules ORDER BY updated_at DESC").fetchall()
        c.close()
    return [dict(r) for r in rows]


def save_appliance_rule(body: dict) -> dict:
    title = str(body.get("title") or "").strip()[:60]
    if not title:
        return {"ok": False, "error": "卡片名称不能为空"}
    rid = str(body.get("id") or "").strip() or uuid.uuid4().hex[:10]
    now = int(time.time())
    with _DB_LOCK:
        c = _conn()
        c.execute(
            """INSERT OR REPLACE INTO appliance_rules
               (id, title, room, icon, switch_eid, power_eid, temp_eid, mode_eid, state_eid, updated_at)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
            (
                rid,
                title,
                str(body.get("room") or "").strip()[:32],
                str(body.get("icon") or "🔌").strip()[:8],
                str(body.get("switch_eid") or "").strip()[:120],
                str(body.get("power_eid") or "").strip()[:120],
                str(body.get("temp_eid") or "").strip()[:120],
                str(body.get("mode_eid") or "").strip()[:120],
                str(body.get("state_eid") or "").strip()[:120],
                now,
            ),
        )
        c.commit()
        c.close()
    return {"ok": True, "id": rid, "rules": list_appliance_rules()}


def delete_appliance_rule(rule_id: str) -> dict:
    with _DB_LOCK:
        c = _conn()
        c.execute("DELETE FROM appliance_rules WHERE id = ?", (str(rule_id or ""),))
        c.commit()
        c.close()
    return {"ok": True, "rules": list_appliance_rules()}


def get_library_health(nas: dict | None = None) -> dict:
    """Photo library integrity + backup cadence + NAS disk SMART/temp health summary."""
    meta_path = os.path.join(CACHE_DIR, "meta.json")
    catalog_path = os.path.join(CACHE_DIR, "catalog.txt")
    meta = {}
    if os.path.isfile(meta_path):
        try:
            meta = json.load(open(meta_path, "r", encoding="utf-8")) or {}
        except Exception:
            meta = {}
    last_scan = int(meta.get("last_scan_at") or 0)
    stale_hours = round((time.time() - last_scan) / 3600.0, 1) if last_scan > 0 else None
    cat_lines = 0
    if os.path.isfile(catalog_path):
        try:
            with open(catalog_path, "r", encoding="utf-8", errors="ignore") as f:
                cat_lines = sum(1 for _ in f)
        except Exception:
            pass
    disk_max_temp = None
    disk_warns = []
    if nas:
        temps = [float(s.get("value") or 0) for s in (nas.get("sensors") or [])]
        if temps:
            disk_max_temp = round(max(temps), 1)
        for dk in (nas.get("disks") or []):
            if float(dk.get("percent") or 0) >= 85:
                disk_warns.append(f"{dk.get('mnt')} 已用 {dk.get('percent')}%")
    # Check backup dir freshness
    bak_dir = os.path.join(BASE_DIR, "backups")
    bak_cnt = 0
    if os.path.isdir(bak_dir):
        bak_cnt = len([d for d in os.listdir(bak_dir) if d.startswith(("update-", "data-"))])
    return {
        "ok": True,
        "catalog_count": cat_lines,
        "last_scan_at": last_scan,
        "scan_stale_hours": stale_hours,
        "backup_count": bak_cnt,
        "nas_max_temp_c": disk_max_temp,
        "disk_warnings": disk_warns,
        "status": "warn" if (disk_warns or (stale_hours is not None and stale_hours > 24)) else "ok",
    }


def backfill_energy_history_from_haos(days: int = 14) -> dict:
    """Backfill hourly energy_samples from HAOS Recorder /api/history/period."""
    from services import display_hub as dh
    days = max(1, min(30, int(days or 14)))
    en = dh.get_energy_summary()
    if not en or not en.get("ok"):
        return {"ok": False, "error": "energy overview unavailable"}
    socks = [s for s in (en.get("sockets") or []) if not s.get("is_excluded") and s.get("entity_id")]
    if not socks:
        return {"ok": False, "error": "no active power sensors"}
    id_to_name = {s["entity_id"]: s.get("name") or s["entity_id"] for s in socks}
    eids = list(id_to_name.keys())[:24]
    cfg = dh._load_merged_config()

    end_dt = datetime.datetime.now(datetime.timezone.utc)
    start_dt = end_dt - datetime.timedelta(days=days)
    start_iso = start_dt.strftime("%Y-%m-%dT%H:%M:%SZ")
    end_iso = end_dt.strftime("%Y-%m-%dT%H:%M:%SZ")
    qs = urllib.parse.urlencode({"filter_entity_id": ",".join(eids), "end_time": end_iso})
    try:
        raw = dh._haos_req(cfg, f"/api/history/period/{start_iso}?{qs}", timeout=25.0)
    except Exception as exc:
        return {"ok": False, "error": f"HAOS history fetch failed: {exc}"}
    if not isinstance(raw, list):
        return {"ok": False, "error": "unexpected HAOS history payload"}

    # Aggregate into (day, hour) -> {entity_id: [watts...]}
    buckets: dict[tuple[str, int], dict[str, list[float]]] = {}
    tz_local = datetime.datetime.now().astimezone().tzinfo
    for series in raw:
        if not isinstance(series, list) or not series:
            continue
        eid = str(series[0].get("entity_id") or "")
        if eid not in id_to_name:
            continue
        for pt in series:
            if not isinstance(pt, dict):
                continue
            try:
                val = float(pt.get("state"))
            except Exception:
                continue
            if val < 0 or val > 25000:
                continue
            lc = str(pt.get("last_changed") or pt.get("last_updated") or "")
            if not lc:
                continue
            try:
                dt = datetime.datetime.fromisoformat(lc.replace("Z", "+00:00")).astimezone(tz_local)
            except Exception:
                continue
            key = (dt.strftime("%Y-%m-%d"), dt.hour)
            buckets.setdefault(key, {}).setdefault(eid, []).append(val)

    rows = []
    for (day, hour), ent_map in buckets.items():
        sock_list = []
        tot_w = 0.0
        for eid, vals in ent_map.items():
            avg_w = round(sum(vals) / len(vals), 2)
            tot_w += avg_w
            sock_list.append({"id": eid, "name": id_to_name[eid], "w": avg_w})
        dt_slot = datetime.datetime.strptime(f"{day} {hour:02d}:00:00", "%Y-%m-%d %H:%M:%S")
        rows.append((int(dt_slot.timestamp()), day, hour, round(tot_w, 2), json.dumps(sock_list, ensure_ascii=False)))

    if rows:
        with _DB_LOCK:
            c = _conn()
            c.executemany(
                "INSERT OR IGNORE INTO energy_samples (ts, day, hour, total_power_w, sockets_json) VALUES (?, ?, ?, ?, ?)",
                rows,
            )
            c.commit()
            c.close()
    return {"ok": True, "days": days, "sensors": len(eids), "buckets_inserted": len(rows)}


def run_data_backup(keep: int = 7) -> dict:
    """Safely back up devices.json, framepad_hub.db, and ai_curator.db using SQLite online backup."""
    import shutil
    day = datetime.datetime.now().strftime("%Y%m%d")
    root = os.path.join(BASE_DIR, "backups")
    dst_dir = os.path.join(root, f"data-{day}")
    os.makedirs(dst_dir, exist_ok=True)
    saved = []

    for db_src in (DB_PATH, os.path.join(CACHE_DIR, "ai_curator.db")):
        if not os.path.isfile(db_src):
            continue
        dst_db = os.path.join(dst_dir, os.path.basename(db_src))
        try:
            src_c = sqlite3.connect(db_src, timeout=10)
            dst_c = sqlite3.connect(dst_db, timeout=10)
            src_c.backup(dst_c)
            dst_c.close()
            src_c.close()
            saved.append(os.path.basename(db_src))
        except Exception:
            pass

    dev_src = os.path.join(BASE_DIR, "config", "devices.json")
    if os.path.isfile(dev_src):
        try:
            shutil.copy2(dev_src, os.path.join(dst_dir, "devices.json"))
            saved.append("devices.json")
        except Exception:
            pass

    # Prune old rolling backups
    if os.path.isdir(root):
        old_dirs = sorted(
            [d for d in os.listdir(root) if d.startswith("data-") and os.path.isdir(os.path.join(root, d))],
            reverse=True,
        )
        for old in old_dirs[max(1, keep):]:
            shutil.rmtree(os.path.join(root, old), ignore_errors=True)
    return {"ok": True, "dir": os.path.basename(dst_dir), "files": saved}


_BACKUP_DAEMON_STARTED = False


def start_daily_backup_daemon() -> None:
    global _BACKUP_DAEMON_STARTED
    if _BACKUP_DAEMON_STARTED:
        return
    _BACKUP_DAEMON_STARTED = True

    def _loop() -> None:
        last_day = ""
        while True:
            cur_day = datetime.datetime.now().strftime("%Y%m%d")
            if cur_day != last_day:
                try:
                    run_data_backup(keep=7)
                    from services import video_transcoder as _vt
                    _vt.enforce_storage_budgets()
                    last_day = cur_day
                except Exception:
                    pass
            time.sleep(3600)

    threading.Thread(target=_loop, daemon=True, name="fp-daily-backup").start()


_ALERT_DAEMON_STARTED = False


def start_alert_daemon() -> None:
    """Periodic 45s background loop so time_daily and proactive alerts fire even with no browser open."""
    global _ALERT_DAEMON_STARTED
    if _ALERT_DAEMON_STARTED:
        return
    _ALERT_DAEMON_STARTED = True

    def _loop() -> None:
        while True:
            try:
                from services import display_hub as dh
                run_alert_checks(
                    dh.get_haos_overview(),
                    dh.get_energy_summary(),
                    dh.get_pve_status(),
                    dh.get_nas_details(),
                    dh.get_weather_full(),
                )
            except Exception:
                pass
            time.sleep(45)

    threading.Thread(target=_loop, daemon=True, name="fp-alert-loop").start()
