#!/usr/bin/env python3
"""Monitor HelloKitty services, middleware, host resources, and ERROR logs."""

from __future__ import annotations

import hashlib
import json
import os
import re
import shutil
import socket
import subprocess
import time
import urllib.error
import urllib.request
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path
from typing import Callable

from feishu_alert import (
    FeishuError,
    build_card,
    client_from_env,
    load_env_file,
    mask_user_id,
    message_id_from_result,
    parse_list,
)


SERVICES = {
    "admin-config": ("hellokitty-admin-config", 8086, "hellokitty-park-admin-config-service"),
    "bff": ("hellokitty-bff", 8080, "hellokitty-park-bff-service"),
    "member": ("hellokitty-member", 8083, "hellokitty-park-member-service"),
    "menu": ("hellokitty-menu", 8085, "hellokitty-park-menu-service"),
    "order": ("hellokitty-order", 8081, "hellokitty-park-order-service"),
    "pay": ("hellokitty-pay", 8084, "hellokitty-park-pay-service"),
    "promotion": ("hellokitty-promotion", 8082, "hellokitty-park-promotion-service"),
    "thirdparty": ("hellokitty-thirdparty", 8089, "hellokitty-park-thirdparty-service"),
    "xxl-job": ("hellokitty-xxl-job", 8087, "hellokitty-park-xxl-job-service"),
}
CONTAINERS = (
    "hellokitty-postgres",
    "hellokitty-redis",
    "hellokitty-rabbitmq",
    "hellokitty-nacos",
    "hellokitty-xxl-job-mysql",
    "hellokitty-xxl-job-admin",
)
TCP_DEPENDENCIES = {
    "PostgreSQL": 5432,
    "Redis": 6379,
    "RabbitMQ": 5672,
    "Nacos": 8848,
}
LOG_HEADER = re.compile(r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}")
DEFAULT_URGENT_CATEGORIES = "服务进程异常,服务健康检查异常"
DEFAULT_URGENT_KEYS = "resource:cpu"


def parse_bool(value: str) -> bool:
    return value.strip().lower() in {"1", "true", "yes", "y", "on"}


@dataclass
class CheckResult:
    key: str
    name: str
    ok: bool
    detail: str
    category: str


class Monitor:
    def __init__(self) -> None:
        load_env_file(os.getenv("ALERT_MONITOR_CONFIG", "/etc/hellokitty-alerting/monitor.env"))
        self.feishu_config = os.getenv(
            "FEISHU_CONFIG", "/etc/hellokitty-alerting/feishu.env"
        )
        load_env_file(self.feishu_config)
        self.environment = os.getenv("ALERT_ENV", "UAT")
        self.host = os.getenv("ALERT_HOST_NAME", socket.gethostname())
        self.state_dir = Path(
            os.getenv("ALERT_STATE_DIR", "/var/lib/hellokitty-alerting")
        )
        self.state_path = self.state_dir / "state.json"
        self.log_root = Path(os.getenv("ALERT_LOG_ROOT", "/opt/hellokitty-park/logs"))
        self.failure_threshold = int(os.getenv("ALERT_FAILURE_THRESHOLD", "2"))
        self.error_cooldown = int(os.getenv("ALERT_ERROR_COOLDOWN_SECONDS", "300"))
        self.disk_threshold = float(os.getenv("ALERT_DISK_THRESHOLD_PERCENT", "85"))
        self.memory_threshold = float(os.getenv("ALERT_MEMORY_THRESHOLD_PERCENT", "90"))
        self.cpu_threshold = float(os.getenv("ALERT_CPU_THRESHOLD_PERCENT", "90"))
        self.urgent_phone_enabled = parse_bool(
            os.getenv("ALERT_URGENT_PHONE_ENABLED", "false")
        )
        self.urgent_phone_users = parse_list(os.getenv("FEISHU_URGENT_OPEN_IDS", ""))
        self.urgent_phone_user_id_type = os.getenv("FEISHU_URGENT_USER_ID_TYPE", "open_id")
        self.urgent_categories = set(
            parse_list(os.getenv("ALERT_URGENT_CATEGORIES", DEFAULT_URGENT_CATEGORIES))
        )
        self.urgent_keys = set(parse_list(os.getenv("ALERT_URGENT_KEYS", DEFAULT_URGENT_KEYS)))
        self.state = self._load_state()
        self.client = client_from_env(self.feishu_config)
        self.receive_id = os.getenv("FEISHU_CHAT_ID", "")

    def _load_state(self) -> dict:
        self.state_dir.mkdir(parents=True, exist_ok=True)
        if not self.state_path.exists():
            return {"checks": {}, "logs": {}}
        try:
            return json.loads(self.state_path.read_text(encoding="utf-8"))
        except (json.JSONDecodeError, OSError):
            return {"checks": {}, "logs": {}}

    def _save_state(self) -> None:
        temporary = self.state_path.with_suffix(".tmp")
        temporary.write_text(
            json.dumps(self.state, ensure_ascii=False, indent=2), encoding="utf-8"
        )
        temporary.replace(self.state_path)

    @staticmethod
    def _run(command: list[str], timeout: int = 10) -> subprocess.CompletedProcess[str]:
        return subprocess.run(
            command,
            text=True,
            capture_output=True,
            timeout=timeout,
            check=False,
        )

    def check_supervisor(self) -> list[CheckResult]:
        process = self._run(["supervisorctl", "status"])
        statuses: dict[str, str] = {}
        for line in process.stdout.splitlines():
            parts = line.split()
            if len(parts) >= 2:
                statuses[parts[0]] = parts[1]
        return [
            CheckResult(
                key=f"supervisor:{service}",
                name=f"{name} 进程",
                ok=statuses.get(supervisor) == "RUNNING",
                detail=f"Supervisor 状态：{statuses.get(supervisor, 'NOT_FOUND')}",
                category="服务进程异常",
            )
            for name, (supervisor, _, service) in SERVICES.items()
        ]

    def check_health(self) -> list[CheckResult]:
        results: list[CheckResult] = []
        for name, (_, port, service) in SERVICES.items():
            url = f"http://127.0.0.1:{port}/actuator/health"
            ok = False
            detail = ""
            try:
                with urllib.request.urlopen(url, timeout=4) as response:
                    body = response.read().decode("utf-8", errors="replace")
                    payload = json.loads(body)
                    ok = response.status == 200 and payload.get("status") == "UP"
                    detail = f"HTTP {response.status}, status={payload.get('status', 'UNKNOWN')}"
            except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as error:
                detail = str(error)
            results.append(
                CheckResult(
                    key=f"health:{service}",
                    name=f"{name} 健康检查",
                    ok=ok,
                    detail=detail,
                    category="服务健康检查异常",
                )
            )
        return results

    def check_containers(self) -> list[CheckResult]:
        results: list[CheckResult] = []
        for container in CONTAINERS:
            process = self._run(
                ["docker", "inspect", "-f", "{{.State.Status}}", container]
            )
            status = process.stdout.strip() if process.returncode == 0 else "NOT_FOUND"
            results.append(
                CheckResult(
                    key=f"container:{container}",
                    name=f"{container} 容器",
                    ok=status == "running",
                    detail=f"Docker 状态：{status}",
                    category="中间件容器异常",
                )
            )
        return results

    def check_tcp_dependencies(self) -> list[CheckResult]:
        results: list[CheckResult] = []
        for name, port in TCP_DEPENDENCIES.items():
            try:
                with socket.create_connection(("127.0.0.1", port), timeout=3):
                    ok = True
                    detail = f"127.0.0.1:{port} 可连接"
            except OSError as error:
                ok = False
                detail = f"127.0.0.1:{port} 连接失败：{error}"
            results.append(
                CheckResult(
                    key=f"tcp:{name}",
                    name=f"{name} 端口",
                    ok=ok,
                    detail=detail,
                    category="中间件连接异常",
                )
            )
        return results

    @staticmethod
    def _memory_percent() -> float:
        values: dict[str, int] = {}
        for line in Path("/proc/meminfo").read_text(encoding="utf-8").splitlines():
            key, value = line.split(":", 1)
            values[key] = int(value.strip().split()[0])
        total = values["MemTotal"]
        available = values.get("MemAvailable", values.get("MemFree", 0))
        return (total - available) * 100 / total

    @staticmethod
    def _cpu_percent() -> float:
        def sample() -> tuple[int, int]:
            values = [
                int(value)
                for value in Path("/proc/stat")
                .read_text(encoding="utf-8")
                .splitlines()[0]
                .split()[1:]
            ]
            idle = values[3] + values[4]
            return sum(values), idle

        total_start, idle_start = sample()
        time.sleep(0.2)
        total_end, idle_end = sample()
        total_delta = total_end - total_start
        if total_delta <= 0:
            return 0
        return (1 - (idle_end - idle_start) / total_delta) * 100

    def check_resources(self) -> list[CheckResult]:
        disk = shutil.disk_usage("/")
        disk_percent = disk.used * 100 / disk.total
        memory_percent = self._memory_percent()
        cpu_percent = self._cpu_percent()
        return [
            CheckResult(
                key="resource:disk",
                name="根磁盘使用率",
                ok=disk_percent < self.disk_threshold,
                detail=f"{disk_percent:.1f}%（阈值 {self.disk_threshold:.0f}%）",
                category="服务器资源异常",
            ),
            CheckResult(
                key="resource:memory",
                name="内存使用率",
                ok=memory_percent < self.memory_threshold,
                detail=f"{memory_percent:.1f}%（阈值 {self.memory_threshold:.0f}%）",
                category="服务器资源异常",
            ),
            CheckResult(
                key="resource:cpu",
                name="CPU 使用率",
                ok=cpu_percent < self.cpu_threshold,
                detail=f"{cpu_percent:.1f}%（阈值 {self.cpu_threshold:.0f}%）",
                category="服务器资源异常",
            ),
        ]

    def send_check_alert(self, result: CheckResult, recovered: bool = False) -> None:
        title = (
            f"服务恢复 | {result.name}"
            if recovered
            else f"{result.category} | {result.name}"
        )
        template = "green" if recovered else "red"
        card = build_card(
            title=title,
            template=template,
            fields=[
                ("环境", self.environment),
                ("主机", self.host),
                ("检查项", result.name),
                ("状态", "已恢复" if recovered else "异常"),
                ("检查时间", datetime.now().astimezone().strftime("%Y-%m-%d %H:%M:%S %Z")),
            ],
            body=result.detail,
            footer="HelloKitty 服务与服务器监控",
        )
        send_result = self.client.send_card(self.receive_id, card)
        if not recovered and self.should_phone_urgent(result):
            self.send_phone_urgent(
                message_id_from_result(send_result),
                f"{result.category} | {result.name}",
            )

    def should_phone_urgent(self, result: CheckResult) -> bool:
        if not self.urgent_phone_enabled:
            return False
        if not self.urgent_phone_users:
            return False
        return result.key in self.urgent_keys or result.category in self.urgent_categories

    def send_phone_urgent(self, message_id: str, context: str) -> None:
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

    def process_check(self, result: CheckResult) -> None:
        check_state = self.state.setdefault("checks", {}).setdefault(
            result.key, {"failures": 0, "alerted": False, "detail": ""}
        )
        if result.ok:
            if check_state.get("alerted"):
                self.send_check_alert(result, recovered=True)
            check_state.update({"failures": 0, "alerted": False, "detail": result.detail})
            return

        check_state["failures"] = int(check_state.get("failures", 0)) + 1
        check_state["detail"] = result.detail
        if (
            check_state["failures"] >= self.failure_threshold
            and not check_state.get("alerted")
        ):
            self.send_check_alert(result)
            check_state["alerted"] = True

    def scan_error_logs(self) -> None:
        now = int(time.time())
        log_states = self.state.setdefault("logs", {})
        for name, (_, _, service) in SERVICES.items():
            path = self.log_root / name / f"{service}-error.log"
            if not path.exists():
                continue
            stat = path.stat()
            key = str(path)
            log_state = log_states.setdefault(
                key,
                {
                    "inode": stat.st_ino,
                    "offset": stat.st_size,
                    "last_alert_at": 0,
                    "pending": "",
                    "pending_count": 0,
                },
            )
            if log_state.get("inode") != stat.st_ino or stat.st_size < log_state.get(
                "offset", 0
            ):
                log_state.update({"inode": stat.st_ino, "offset": 0})

            offset = int(log_state.get("offset", 0))
            if stat.st_size > offset:
                with path.open("rb") as log_file:
                    log_file.seek(offset)
                    new_text = log_file.read(128 * 1024).decode("utf-8", errors="replace")
                    log_state["offset"] = log_file.tell()
                if new_text.strip():
                    first_event = self._first_log_event(new_text)
                    log_state["pending"] = first_event
                    log_state["pending_count"] = int(log_state.get("pending_count", 0)) + 1

            pending = log_state.get("pending", "")
            if pending and now - int(log_state.get("last_alert_at", 0)) >= self.error_cooldown:
                digest = hashlib.sha256(pending.encode("utf-8")).hexdigest()[:12]
                card = build_card(
                    title=f"应用 ERROR 日志 | {name}",
                    template="red",
                    fields=[
                        ("环境", self.environment),
                        ("主机", self.host),
                        ("服务", service),
                        ("新增批次", log_state.get("pending_count", 1)),
                        ("日志标识", digest),
                        (
                            "告警时间",
                            datetime.now().astimezone().strftime("%Y-%m-%d %H:%M:%S %Z"),
                        ),
                    ],
                    body=f"日志文件：{path}\n\n```text\n{pending[:3000]}\n```",
                    footer="HelloKitty ERROR 日志监控（5 分钟聚合）",
                )
                self.client.send_card(self.receive_id, card)
                log_state.update(
                    {
                        "last_alert_at": now,
                        "pending": "",
                        "pending_count": 0,
                    }
                )

    @staticmethod
    def _first_log_event(text: str) -> str:
        lines = text.strip().splitlines()
        event: list[str] = []
        for line in lines:
            if event and LOG_HEADER.match(line):
                break
            event.append(line)
            if len(event) >= 40:
                break
        return "\n".join(event)

    def run(self) -> int:
        check_groups: list[Callable[[], list[CheckResult]]] = [
            self.check_supervisor,
            self.check_health,
            self.check_containers,
            self.check_tcp_dependencies,
            self.check_resources,
        ]
        try:
            for check_group in check_groups:
                for result in check_group():
                    self.process_check(result)
            self.scan_error_logs()
            return 0
        except (FeishuError, OSError, subprocess.SubprocessError) as error:
            print(f"Monitor execution failed: {error}")
            return 1
        finally:
            self._save_state()


if __name__ == "__main__":
    raise SystemExit(Monitor().run())
