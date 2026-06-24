#!/usr/bin/env python3
"""Send a Jenkins release result through the shared Feishu app bot."""

from __future__ import annotations

import argparse
import os
import socket
import time
from datetime import datetime

from feishu_alert import FeishuError, build_card, client_from_env


MODULE_FLAGS = (
    ("DEPLOY_MENU", "menu"),
    ("DEPLOY_MEMBER", "member"),
    ("DEPLOY_ADMIN_CONFIG", "admin-config"),
    ("DEPLOY_PROMOTION", "promotion"),
    ("DEPLOY_PAY", "pay"),
    ("DEPLOY_ORDER", "order"),
    ("DEPLOY_THIRDPARTY", "thirdparty"),
    ("DEPLOY_XXL_JOB", "xxl-job"),
    ("DEPLOY_BFF", "bff"),
)


def selected_modules() -> str:
    modules = [name for flag, name in MODULE_FLAGS if os.getenv(flag, "false").lower() == "true"]
    return ", ".join(modules) if modules else "-"


def format_duration(seconds: int) -> str:
    minutes, seconds = divmod(max(seconds, 0), 60)
    hours, minutes = divmod(minutes, 60)
    if hours:
        return f"{hours}h {minutes}m {seconds}s"
    if minutes:
        return f"{minutes}m {seconds}s"
    return f"{seconds}s"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--config", default="/etc/hellokitty-alerting/feishu.env")
    parser.add_argument("--exit-code", type=int, required=True)
    parser.add_argument("--started-at", type=int, required=True)
    args = parser.parse_args()

    succeeded = args.exit_code == 0
    status = "发布成功" if succeeded else "发布失败"
    template = "green" if succeeded else "red"
    now = int(time.time())
    environment = os.getenv("DEPLOY_ENV", "UAT")
    branch = os.getenv("GIT_BRANCH", "unknown")
    build_number = os.getenv("BUILD_NUMBER", "-")
    build_url = os.getenv("BUILD_URL", "")
    fields = [
        ("环境", environment),
        ("状态", status),
        ("分支", branch),
        ("模块", selected_modules()),
        ("构建编号", f"#{build_number}"),
        ("发布耗时", format_duration(now - args.started_at)),
        ("完成时间", datetime.now().astimezone().strftime("%Y-%m-%d %H:%M:%S %Z")),
        ("主机", socket.gethostname()),
    ]
    body = "" if succeeded else f"Jenkins 构建退出码：{args.exit_code}"

    try:
        client = client_from_env(args.config)
        card = build_card(
            title=f"{status} | HelloKitty {environment}",
            template=template,
            fields=fields,
            body=body,
            action_url=build_url,
            action_text="查看执行日志",
            footer="HelloKitty Jenkins 发布通知",
        )
        client.send_card(os.getenv("FEISHU_CHAT_ID", ""), card)
        return 0
    except FeishuError as error:
        print(f"Release notification failed: {error}")
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
