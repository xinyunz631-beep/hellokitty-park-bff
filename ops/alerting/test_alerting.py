#!/usr/bin/env python3

from __future__ import annotations

import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
from unittest.mock import patch

from external_probe import parse_targets
from feishu_alert import FeishuClient, build_card, message_id_from_result
from monitor import CheckResult, Monitor
from patch_jenkins_config import MARKER, patch as patch_jenkins_config


class AlertingTest(unittest.TestCase):
    def test_build_card_contains_fields_and_body(self) -> None:
        card = build_card(
            title="发布失败",
            template="red",
            fields=[("环境", "UAT"), ("模块", "order")],
            body="exit code 1",
        )

        self.assertEqual("red", card["header"]["template"])
        self.assertIn("**环境**", card["elements"][0]["fields"][0]["text"]["content"])
        self.assertIn("exit code 1", card["elements"][2]["text"]["content"])

    def test_first_log_event_stops_at_next_header(self) -> None:
        text = "\n".join(
            [
                "2026-06-06T12:00:00.000+08:00 ERROR first",
                "java.lang.IllegalStateException: failed",
                "    at example.Service.call(Service.java:1)",
                "2026-06-06T12:00:01.000+08:00 ERROR second",
            ]
        )

        event = Monitor._first_log_event(text)

        self.assertIn("ERROR first", event)
        self.assertNotIn("ERROR second", event)

    def test_jenkins_patch_is_idempotent(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            config = Path(directory) / "config.xml"
            root = ET.Element("project")
            builders = ET.SubElement(root, "builders")
            shell = ET.SubElement(builders, "hudson.tasks.Shell")
            command = ET.SubElement(shell, "command")
            command.text = "set -euo pipefail\necho deploy\n"
            ET.ElementTree(root).write(config, encoding="UTF-8", xml_declaration=True)

            backup = patch_jenkins_config(config)
            second_backup = patch_jenkins_config(config)
            patched_command = (
                ET.parse(config)
                .getroot()
                .find("./builders/hudson.tasks.Shell/command")
                .text
            )

            self.assertIsNotNone(backup)
            self.assertTrue(backup.exists())
            self.assertIsNone(second_backup)
            self.assertEqual(1, patched_command.count(MARKER))

    def test_message_id_from_result(self) -> None:
        result = {"data": {"message_id": "om_test"}}

        self.assertEqual("om_test", message_id_from_result(result))

    def test_urgent_phone_uses_message_id_and_user_list(self) -> None:
        calls = []

        def fake_request(method: str, url: str, **kwargs) -> dict:
            calls.append((method, url, kwargs))
            if "/auth/v3/tenant_access_token/internal" in url:
                return {"code": 0, "tenant_access_token": "tenant-token"}
            return {"code": 0, "data": {"invalid_user_id_list": []}}

        with patch("feishu_alert.request_json", side_effect=fake_request):
            client = FeishuClient("cli_test", "secret")
            client.urgent_message(
                "om_message",
                ["ou_user_1", " "],
                urgent_type="phone",
                user_id_type="open_id",
            )

        self.assertEqual("PATCH", calls[1][0])
        self.assertIn("/im/v1/messages/om_message/urgent_phone", calls[1][1])
        self.assertIn("user_id_type=open_id", calls[1][1])
        self.assertEqual({"user_id_list": ["ou_user_1"]}, calls[1][2]["payload"])

    def test_reply_text_uses_message_reply_endpoint(self) -> None:
        calls = []

        def fake_request(method: str, url: str, **kwargs) -> dict:
            calls.append((method, url, kwargs))
            if "/auth/v3/tenant_access_token/internal" in url:
                return {"code": 0, "tenant_access_token": "tenant-token"}
            return {"code": 0, "data": {"message_id": "om_reply"}}

        with patch("feishu_alert.request_json", side_effect=fake_request):
            client = FeishuClient("cli_test", "secret")
            client.reply_text("om_parent", "已处理，结论：no-backend-gap")

        self.assertEqual("POST", calls[1][0])
        self.assertIn("/im/v1/messages/om_parent/reply", calls[1][1])
        self.assertEqual(
            {
                "msg_type": "text",
                "content": "{\"text\": \"已处理，结论：no-backend-gap\"}",
            },
            calls[1][2]["payload"],
        )

    def test_monitor_phone_urgent_uses_group_message(self) -> None:
        calls = []

        class FakeClient:
            def send_card(self, receive_id: str, card: dict) -> dict:
                calls.append(("send_card", receive_id, card))
                return {"code": 0, "data": {"message_id": "om_group"}}

            def urgent_message(
                self,
                message_id: str,
                user_id_list: list[str],
                *,
                urgent_type: str = "phone",
                user_id_type: str = "open_id",
            ) -> dict:
                calls.append(
                    ("urgent_message", message_id, user_id_list, urgent_type, user_id_type)
                )
                return {"code": 0, "data": {"invalid_user_id_list": []}}

        monitor = object.__new__(Monitor)
        monitor.environment = "UAT"
        monitor.host = "uat-host"
        monitor.receive_id = "oc_chat"
        monitor.client = FakeClient()
        monitor.urgent_phone_enabled = True
        monitor.urgent_phone_users = ["ou_user_1", "ou_user_2"]
        monitor.urgent_phone_user_id_type = "open_id"
        monitor.urgent_categories = {"服务进程异常"}
        monitor.urgent_keys = set()

        monitor.send_check_alert(
            CheckResult(
                key="service:order",
                name="order",
                ok=False,
                detail="down",
                category="服务进程异常",
            )
        )

        self.assertEqual("oc_chat", calls[0][1])
        self.assertEqual(
            ("urgent_message", "om_group", ["ou_user_1", "ou_user_2"], "phone", "open_id"),
            calls[1],
        )

    def test_list_chat_members_reads_open_ids(self) -> None:
        calls = []

        def fake_request(method: str, url: str, **kwargs) -> dict:
            calls.append((method, url, kwargs))
            if "/auth/v3/tenant_access_token/internal" in url:
                return {"code": 0, "tenant_access_token": "tenant-token"}
            return {
                "code": 0,
                "data": {
                    "items": [
                        {
                            "member_id_type": "open_id",
                            "member_id": "ou_user_1",
                            "name": "张三",
                        }
                    ],
                    "has_more": False,
                },
            }

        with patch("feishu_alert.request_json", side_effect=fake_request):
            client = FeishuClient("cli_test", "secret")
            members = client.list_chat_members("oc_chat")

        self.assertEqual("ou_user_1", members[0]["member_id"])
        self.assertEqual("GET", calls[1][0])
        self.assertIn("/im/v1/chats/oc_chat/members", calls[1][1])

    def test_direct_phone_urgent_sends_private_card_per_user(self) -> None:
        calls = []
        message_counter = {"value": 0}

        def fake_request(method: str, url: str, **kwargs) -> dict:
            calls.append((method, url, kwargs))
            if "/auth/v3/tenant_access_token/internal" in url:
                return {"code": 0, "tenant_access_token": "tenant-token"}
            if "/im/v1/messages?" in url:
                message_counter["value"] += 1
                return {"code": 0, "data": {"message_id": f"om_{message_counter['value']}"}}
            return {"code": 0, "msg": "success"}

        with patch("feishu_alert.request_json", side_effect=fake_request):
            client = FeishuClient("cli_test", "secret")
            results = client.send_direct_phone_urgent_cards(
                ["ou_user_1", "ou_user_2"],
                build_card(title="测试", template="red", fields=[]),
            )

        post_urls = [call[1] for call in calls if call[0] == "POST" and "/im/v1/messages?" in call[1]]
        patch_urls = [call[1] for call in calls if call[0] == "PATCH"]
        self.assertEqual(2, len(results))
        self.assertEqual(2, len(post_urls))
        self.assertEqual(2, len(patch_urls))
        self.assertIn("receive_id_type=open_id", post_urls[0])
        self.assertEqual("ou_user_1", calls[1][2]["payload"]["receive_id"])
        self.assertEqual({"user_id_list": ["ou_user_1"]}, calls[3][2]["payload"])

    def test_direct_phone_urgent_keeps_partial_failures(self) -> None:
        def fake_request(method: str, url: str, **kwargs) -> dict:
            if "/auth/v3/tenant_access_token/internal" in url:
                return {"code": 0, "tenant_access_token": "tenant-token"}
            if kwargs.get("payload", {}).get("receive_id") == "ou_blocked":
                raise Exception("blocked")
            if "/im/v1/messages?" in url:
                return {"code": 0, "data": {"message_id": "om_ok"}}
            return {"code": 0, "msg": "success"}

        def wrapped_request(method: str, url: str, **kwargs) -> dict:
            from feishu_alert import FeishuError

            try:
                return fake_request(method, url, **kwargs)
            except Exception as error:
                raise FeishuError(str(error)) from error

        with patch("feishu_alert.request_json", side_effect=wrapped_request):
            client = FeishuClient("cli_test", "secret")
            results = client.send_direct_phone_urgent_cards(
                ["ou_ok", "ou_blocked"],
                build_card(title="测试", template="red", fields=[]),
            )

        self.assertEqual("", results[0]["error"])
        self.assertIn("blocked", results[1]["error"])

    def test_parse_external_probe_targets(self) -> None:
        targets = parse_targets(
            "BFF=https://hellokitty-uat.yoursite.xin/bff/actuator/health,"
            "SSH=tcp://47.99.149.184:22"
        )

        self.assertEqual("BFF", targets[0].name)
        self.assertEqual("tcp://47.99.149.184:22", targets[1].endpoint)


if __name__ == "__main__":
    unittest.main()
