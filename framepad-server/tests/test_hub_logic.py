#!/usr/bin/env python3
"""Unit tests for FramePad v0.5.19 hub logic (zero external services required)."""
import os
import sys
import tempfile
import unittest

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
if BASE not in sys.path:
    sys.path.insert(0, BASE)


class TestFramePadHubLogic(unittest.TestCase):
    def test_parcel_sms_parser_cainiao(self):
        from services import family_hub as fh
        r = fh.parse_parcel_sms("【菜鸟驿站】凭取件码12-3-4567到阳光花园菜鸟驿站取件。", save=False)
        self.assertTrue(r["ok"])
        self.assertEqual(r["parsed"]["carrier"], "菜鸟驿站")
        self.assertEqual(r["parsed"]["code"], "12-3-4567")

    def test_parcel_sms_parser_fengchao(self):
        from services import family_hub as fh
        r = fh.parse_parcel_sms("【丰巢】您的包裹已放入东门丰巢柜，取件码：884210，请及时领取。", save=False)
        self.assertTrue(r["ok"])
        self.assertEqual(r["parsed"]["carrier"], "丰巢")
        self.assertEqual(r["parsed"]["code"], "884210")

    def test_parcel_sms_parser_empty(self):
        from services import family_hub as fh
        r = fh.parse_parcel_sms("今天天气真好")
        self.assertFalse(r["ok"])

    def test_kids_crud_and_checkin(self):
        from services import family_hub as fh
        with tempfile.TemporaryDirectory() as td:
            orig_db = fh.DB_PATH
            fh.DB_PATH = os.path.join(td, "hub.db")
            try:
                d0 = fh.get_kids_dashboard("2026-12-31")
                self.assertTrue(d0["ok"])
                self.assertGreaterEqual(len(d0["habits"]), 1)
                hid = d0["habits"][0]["id"]
                t1 = fh.toggle_kid_checkin(hid, "2026-12-31")
                self.assertTrue(t1["done"])
                t2 = fh.toggle_kid_checkin(hid, "2026-12-31")
                self.assertFalse(t2["done"])
                s = fh.save_kid_schedule({"kid": "浩浩", "weekday": 4, "time_slot": "16:30", "subject": "围棋"})
                self.assertTrue(s["ok"])
                d1 = fh.get_kids_dashboard("2026-12-31")
                self.assertEqual(len(d1["today_schedule"]), 1)
            finally:
                fh.DB_PATH = orig_db

    def test_reminder_and_consumable_reset(self):
        from services import family_hub as fh
        with tempfile.TemporaryDirectory() as td:
            orig_db = fh.DB_PATH
            fh.DB_PATH = os.path.join(td, "hub.db")
            try:
                r = fh.save_reminder({"kind": "consumable", "title": "净水器滤芯", "total_days": 180, "due_date": "2027-01-05"})
                self.assertTrue(r["ok"])
                lst = fh.list_reminders()
                self.assertEqual(len(lst["reminders"]), 1)
                self.assertTrue(lst["reminders"][0]["urgent"])
                rst = fh.reset_consumable(r["id"])
                self.assertTrue(rst["ok"])
                lst2 = fh.list_reminders()
                self.assertFalse(lst2["reminders"][0]["urgent"])
            finally:
                fh.DB_PATH = orig_db

    def test_snmp_proto_allowlist(self):
        from services import nas_snmp_bridge as nsb
        with self.assertRaises(ValueError):
            nsb.build_snmp_auth({"version": "v3", "host": "10.0.0.1", "auth_proto": "BOGUS"}, 2, 1)
        args = nsb.build_snmp_auth({"version": "v3", "host": "10.0.0.1", "auth_proto": "SHA", "priv_proto": "AES"}, 2, 1)
        self.assertIn("--", args)

    def test_print_pdf_export(self):
        from PIL import Image
        from services import video_transcoder as vt
        with tempfile.TemporaryDirectory() as td:
            p1 = os.path.join(td, "a.jpg")
            p2 = os.path.join(td, "b.jpg")
            Image.new("RGB", (640, 480), (20, 120, 200)).save(p1)
            Image.new("RGB", (480, 640), (200, 90, 40)).save(p2)
            for layout in ("grid9", "6inch", "polaroid"):
                pdf, err = vt.generate_print_pdf([{"path": p1, "caption": "测试1"}, {"path": p2, "caption": "测试2"}], layout=layout)
                self.assertEqual(err, "")
                self.assertTrue(pdf.startswith(b"%PDF"))

    def test_city_extract(self):
        from services import vision_and_ops_hub as vo
        self.assertEqual(vo._extract_city("镇江市 · 京口区"), "镇江")
        self.assertEqual(vo._extract_city("江苏南京玄武湖"), "南京")

    def test_thumb_width_bucketing(self):
        from services import photo_server as ps
        self.assertEqual(ps._bucket_thumb_width(360, 2048), 480)
        self.assertEqual(ps._bucket_thumb_width(720, 2048), 720)
        self.assertEqual(ps._bucket_thumb_width(1200, 2048), 1280)
        self.assertEqual(ps._bucket_thumb_width(3000, 1500), 1500)
        self.assertEqual(ps._bucket_thumb_width(None, 2048), 2048)

    def test_storage_budget_status(self):
        from services import video_transcoder as vt
        st = vt.enforce_storage_budgets()
        self.assertTrue(st["ok"])
        self.assertIn("video_cache_mb", st)

    def test_nas_cpu_vs_disk_temp_thresholds(self):
        from services import smart_hub as sh
        with tempfile.TemporaryDirectory() as td:
            orig_db = sh.DB_PATH
            sh.DB_PATH = os.path.join(td, "hub.db")
            sh._LAST_FIRED.clear()
            try:
                nas = {"sensors": [
                    {"label": "[威联通] CPU", "value": 56.0},
                    {"label": "[威联通] HDD1", "value": 56.0},
                ]}
                fired = sh.run_alert_checks(haos=None, energy=None, pve=None, nas=nas, weather=None)
                titles = [f["title"] for f in fired]
                self.assertFalse(any("CPU" in t for t in titles), f"CPU 56C should not alert: {titles}")
                self.assertTrue(any("HDD1" in t for t in titles), f"HDD 56C should alert: {titles}")
            finally:
                sh.DB_PATH = orig_db
                sh._LAST_FIRED.clear()


if __name__ == "__main__":
    unittest.main()
