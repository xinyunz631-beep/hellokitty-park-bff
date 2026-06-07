#!/usr/bin/env python3
"""Probe HelloKitty UAT from an external host and send Feishu alerts."""

from __future__ import annotations

import json
import os
import socket
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path

from feishu_alert import (
    FeishuError,
    build_card,
    client_from_env,
    load_env_file,
    mask_user_id,
    message_id_from_result,
    parse_list,
)
from monitor import parse_bool


DEFAULT_TARGETS = (
    "BFF=https://hellokitty-uat.yoursite.xin/bff/actuator/health,"
    "AdminConfig=http://47.99.149.184:8086/actuator/health,"
    "SSH=tcp://47.99.149.184:22"
)


@dataclass
class ProbeTarget:
    name: str
    endpoint: str


@dataclass
class ProbeResult:
    key: str
    name: str
    endpoint: str
    ok: bool
    detail: str


def parse_targets(value: str) -> list[ProbeTarget]:
    targets: list[ProbeTarget] = []
    for item in parse_list(value):
        if "=" not in item:
            raise ValueError(f"Invalid probe target: {item}")
        name, endpoint = item.split("=", 1)
        name = name.strip()
        endpoint = endpoint.strip()
        if not name or not endpoint:
            raise ValueError(f"Invalid probe target: {item}")
        targets.append(ProbeTarget(name=name, endpoint=endpoint))
    return targets


class ExternalProbe:
    def __init__(self) -> None:
        load_env_file(os.getenv("EXTERNAL_PROBE_CONFIG", "/etc/hellokitty-alerting/external-probe.env"))
        self.feishu_config = os.getenv("FEISHU_CONFIG", "/etc/hellokitty-alerting/feishu.env")
        load_env_file(self.feishu_config)
        self.environment = os.getenv("ALERT_ENV", "UAT")
        self.probe_host = os.getenv("EXTERNAL_PROBE_HOST_NAME", socket.gethostname())
        self.timeout = float(os.getenv("EXTERNAL_PROBE_TIMEOUT_SECONDS", "5"))
        self.failure_threshold = int(os.getenv("EXTERNAL_PROBE_FAILURE_THRESHOLD", "2"))
        self.recovery_alert = parse_bool(os.getenv("EXTERNAL_PROBE_RECOVERY_ALERT", "true"))
        self.state_dir = Path(os.getenv("ALERT_STATE_DIR", "/var/lib/hellokitty-alerting"))
        self.state_path = self.state_dir / "external-probe-state.json"
        self.targets = parse_targets(os.getenv("EXTERNAL_PROBE_TARGETS", DEFAULT_TARGETS))
        self.client = client_from_env(self.feishu_config)
        self.receive_id = os.getenv("FEISHU_CHAT_ID", "")
        self.urgent_phone_enabled = parse_bool(os.getenv("ALERT_URGENT_PHONE_ENABLED", "false"))
        self.urgent_phone_users = parse_list(os.getenv("FEISHU_URGENT_OPEN_IDS", ""))
        self.urgent_phone_user_id_type = os.getenv("FEISHU_URGENT_USER_ID_TYPE", "open_id")
        self.state = self._load_state()

    def _load_state(self) -> dict:
        self.state_dir.mkdir(parents=True, exist_ok=True)
        if not self.state_path.exists():
            return {"checks": {}}
        try:
            return json.loads(self.state_path.read_text(encoding="utf-8"))
        except (json.JSONDecodeError, OSError):
            return {"checks": {}}

    def _save_state(self) -> None:
        temporary = self.state_path.with_suffix(".tmp")
        temporary.write_text(
            json.dumps(self.state, ensure_ascii=False, indent=2), encoding="utf-8"
        )
        temporary.replace(self.state_path)

    def check_target(self, target: ProbeTarget) -> ProbeResult:
        parsed = urllib.parse.urlparse(target.endpoint)
        key = f"external:{target.name}:{target.endpoint}"
        try:
            if parsed.scheme == "tcp":
                host = parsed.hostname or ""
                port = parsed.port
                if not host or not port:
                    raise OSError("tcp endpoint must include host and port")
                with socket.create_connection((host, port), timeout=self.timeout):
                    return ProbeResult(key, target.name, target.endpoint, True, "TCP 可连接")

            request = urllib.request.Request(
                target.endpoint,
                headers={"User-Agent": "hellokitty-external-probe/1.0"},
            )
            with urllib.request.urlopen(request, timeout=self.timeout) as response:
                body = response.read(2048).decode("utf-8", errors="replace")
                detail = f"HTTP {response.status}"
                ok = 200 <= response.status < 400
                try:
                    payload = json.loads(body)
                    if isinstance(payload, dict) and "status" in payload:
                        ok = ok and payload.get("status") == "UP"
                        detail = f"{detail}, status={payload.get('status')}"
                except json.JSONDecodeError:
                    pass
                return ProbeResult(key, target.name, target.endpoint, ok, detail)
        except (OSError, TimeoutError, urllib.error.URLError) as error:
            return ProbeResult(key, target.name, target.endpoint, False, str(error))

    def send_alert(self, result: ProbeResult, recovered: bool = False) -> None:
        title = (
            f"外部探活恢复 | {result.name}"
            if recovered
            else f"外部探活异常 | {result.name}"
        )
        card = build_card(
            title=title,
            template="green" if recovered else "red",
            fields=[
                ("环境", self.environment),
                ("探活机", self.probe_host),
                ("目标", result.name),
                ("地址", result.endpoint),
                ("状态", "已恢复" if recovered else "异常"),
                ("检查时间", datetime.now().astimezone().strftime("%Y-%m-%d %H:%M:%S %Z")),
            ],
            body=result.detail,
            footer="HelloKitty 外部存活探测",
        )
        send_result = self.client.send_card(self.receive_id, card)
        if not recovered:
            self.send_phone_urgent(message_id_from_result(send_result), title)

    def send_phone_urgent(self, message_id: str, context: str) -> None:
        if not self.urgent_phone_enabled or not self.urgent_phone_users:
            return
        try:
            result = self.client.urgent_message(
                message_id,
                self.urgent_phone_users,
                urgent_type="phone",
                user_id_type=self.urgent_phone_user_id_type,
            )
            invalid_users = (result.get("data") or {}).get("invalid_user_id_list") or []
            if invalid_users:
                masked = ",".join(mask_user_id(user) for user in invalid_users)
                print(f"Phone urgent invalid users for {context}: {masked}")
        except FeishuError as error:
            print(f"Phone urgent failed for {context}: {error}")

    def process_result(self, result: ProbeResult) -> None:
        check_state = self.state.setdefault("checks", {}).setdefault(
            result.key, {"failures": 0, "alerted": False, "detail": ""}
        )
        if result.ok:
            if check_state.get("alerted") and self.recovery_alert:
                self.send_alert(result, recovered=True)
            check_state.update({"failures": 0, "alerted": False, "detail": result.detail})
            return

        check_state["failures"] = int(check_state.get("failures", 0)) + 1
        check_state["detail"] = result.detail
        if (
            check_state["failures"] >= self.failure_threshold
            and not check_state.get("alerted")
        ):
            self.send_alert(result)
            check_state["alerted"] = True

    def run(self) -> int:
        has_failure = False
        try:
            for target in self.targets:
                result = self.check_target(target)
                has_failure = has_failure or not result.ok
                self.process_result(result)
            return 1 if has_failure else 0
        except (FeishuError, OSError) as error:
            print(f"External probe execution failed: {error}")
            return 1
        finally:
            self._save_state()


if __name__ == "__main__":
    raise SystemExit(ExternalProbe().run())
