#!/usr/bin/env python3

from __future__ import annotations

import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

from feishu_alert import build_card
from monitor import Monitor
from patch_jenkins_config import MARKER, patch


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

            backup = patch(config)
            second_backup = patch(config)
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


if __name__ == "__main__":
    unittest.main()
