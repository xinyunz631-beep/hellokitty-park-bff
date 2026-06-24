#!/usr/bin/env python3
"""Send HelloKitty operational alerts through a Feishu app bot."""

from __future__ import annotations

import argparse
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Iterable


FEISHU_BASE_URL = "https://open.feishu.cn/open-apis"
DEFAULT_CONFIG = "/etc/hellokitty-alerting/feishu.env"


class FeishuError(RuntimeError):
    pass


def load_env_file(path: str | None) -> None:
    if not path:
        return
    env_path = Path(path)
    if not env_path.exists():
        return
    for raw_line in env_path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        key = key.strip()
        value = value.strip().strip("'\"")
        os.environ.setdefault(key, value)


def request_json(
    method: str,
    url: str,
    *,
    token: str | None = None,
    payload: dict | None = None,
    timeout: int = 10,
) -> dict:
    headers = {"Content-Type": "application/json; charset=utf-8"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8") if payload is not None else None
    request = urllib.request.Request(url, data=body, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            result = json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        raise FeishuError(f"Feishu HTTP {error.code}: {detail[:500]}") from error
    except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as error:
        raise FeishuError(f"Feishu request failed: {error}") from error

    if result.get("code", 0) != 0:
        raise FeishuError(
            f"Feishu API error code={result.get('code')} msg={result.get('msg', 'unknown')}"
        )
    return result


class FeishuClient:
    def __init__(self, app_id: str, app_secret: str, timeout: int = 10) -> None:
        if not app_id or not app_secret:
            raise FeishuError("FEISHU_APP_ID and FEISHU_APP_SECRET are required")
        self.app_id = app_id
        self.app_secret = app_secret
        self.timeout = timeout

    def tenant_access_token(self) -> str:
        result = request_json(
            "POST",
            f"{FEISHU_BASE_URL}/auth/v3/tenant_access_token/internal",
            payload={"app_id": self.app_id, "app_secret": self.app_secret},
            timeout=self.timeout,
        )
        token = result.get("tenant_access_token")
        if not token:
            raise FeishuError("Feishu response did not include tenant_access_token")
        return token

    def list_chats(self) -> list[dict]:
        token = self.tenant_access_token()
        chats: list[dict] = []
        page_token = ""
        while True:
            query = {"page_size": "100"}
            if page_token:
                query["page_token"] = page_token
            result = request_json(
                "GET",
                f"{FEISHU_BASE_URL}/im/v1/chats?{urllib.parse.urlencode(query)}",
                token=token,
                timeout=self.timeout,
            )
            data = result.get("data") or {}
            chats.extend(data.get("items") or [])
            if not data.get("has_more"):
                return chats
            page_token = data.get("page_token", "")

    def list_chat_members(
        self,
        chat_id: str,
        *,
        member_id_type: str = "open_id",
    ) -> list[dict]:
        if not chat_id:
            raise FeishuError("chat_id is required")
        token = self.tenant_access_token()
        members: list[dict] = []
        page_token = ""
        chat_id_path = urllib.parse.quote(chat_id, safe="")
        while True:
            query = {"member_id_type": member_id_type, "page_size": "100"}
            if page_token:
                query["page_token"] = page_token
            result = request_json(
                "GET",
                f"{FEISHU_BASE_URL}/im/v1/chats/{chat_id_path}/members?{urllib.parse.urlencode(query)}",
                token=token,
                timeout=self.timeout,
            )
            data = result.get("data") or {}
            members.extend(data.get("items") or [])
            if not data.get("has_more"):
                return members
            page_token = data.get("page_token", "")

    def send_card(self, receive_id: str, card: dict, *, receive_id_type: str = "chat_id") -> dict:
        if not receive_id:
            raise FeishuError("FEISHU_CHAT_ID or --receive-id is required")
        token = self.tenant_access_token()
        query = urllib.parse.urlencode({"receive_id_type": receive_id_type})
        return request_json(
            "POST",
            f"{FEISHU_BASE_URL}/im/v1/messages?{query}",
            token=token,
            payload={
                "receive_id": receive_id,
                "msg_type": "interactive",
                "content": json.dumps(card, ensure_ascii=False),
            },
            timeout=self.timeout,
        )

    def reply_text(self, message_id: str, text: str) -> dict:
        if not message_id:
            raise FeishuError("message_id is required for reply")
        if not text.strip():
            raise FeishuError("reply text is required")
        token = self.tenant_access_token()
        message_id_path = urllib.parse.quote(message_id, safe="")
        return request_json(
            "POST",
            f"{FEISHU_BASE_URL}/im/v1/messages/{message_id_path}/reply",
            token=token,
            payload={
                "msg_type": "text",
                "content": json.dumps({"text": text}, ensure_ascii=False),
            },
            timeout=self.timeout,
        )

    def send_direct_phone_urgent_cards(
        self,
        user_id_list: list[str],
        card: dict,
        *,
        user_id_type: str = "open_id",
    ) -> list[dict]:
        results: list[dict] = []
        for user_id in [value.strip() for value in user_id_list if value.strip()]:
            try:
                send_result = self.send_card(user_id, card, receive_id_type=user_id_type)
                urgent_result = self.urgent_message(
                    message_id_from_result(send_result),
                    [user_id],
                    urgent_type="phone",
                    user_id_type=user_id_type,
                )
                results.append(
                    {
                        "user_id": user_id,
                        "message_id": message_id_from_result(send_result),
                        "send_code": send_result.get("code", 0),
                        "urgent_code": urgent_result.get("code", 0),
                        "urgent_msg": urgent_result.get("msg", "success"),
                        "error": "",
                    }
                )
            except FeishuError as error:
                results.append(
                    {
                        "user_id": user_id,
                        "message_id": "",
                        "send_code": None,
                        "urgent_code": None,
                        "urgent_msg": "",
                        "error": str(error),
                    }
                )
        return results

    def urgent_message(
        self,
        message_id: str,
        user_id_list: list[str],
        *,
        urgent_type: str = "phone",
        user_id_type: str = "open_id",
    ) -> dict:
        if urgent_type not in {"app", "sms", "phone"}:
            raise FeishuError(f"Unsupported urgent type: {urgent_type}")
        if not message_id:
            raise FeishuError("message_id is required for urgent notification")
        users = [value.strip() for value in user_id_list if value.strip()]
        if not users:
            raise FeishuError("urgent user_id_list is required")

        token = self.tenant_access_token()
        message_id_path = urllib.parse.quote(message_id, safe="")
        query = urllib.parse.urlencode({"user_id_type": user_id_type})
        return request_json(
            "PATCH",
            f"{FEISHU_BASE_URL}/im/v1/messages/{message_id_path}/urgent_{urgent_type}?{query}",
            token=token,
            payload={"user_id_list": users},
            timeout=self.timeout,
        )


def markdown_value(value: object, limit: int = 1000) -> str:
    text = str(value if value is not None else "-").strip() or "-"
    text = text.replace("`", "'")
    if len(text) > limit:
        text = f"{text[: limit - 3]}..."
    return text


def build_card(
    *,
    title: str,
    template: str,
    fields: Iterable[tuple[str, object]],
    body: str = "",
    action_url: str = "",
    action_text: str = "查看详情",
    footer: str = "HelloKitty 乐园自动告警",
) -> dict:
    elements: list[dict] = []
    card_fields = [
        {
            "is_short": True,
            "text": {
                "tag": "lark_md",
                "content": f"**{markdown_value(name, 80)}**\n{markdown_value(value)}",
            },
        }
        for name, value in fields
    ]
    if card_fields:
        elements.append({"tag": "div", "fields": card_fields})
    if body:
        elements.extend(
            [
                {"tag": "hr"},
                {
                    "tag": "div",
                    "text": {
                        "tag": "lark_md",
                        "content": markdown_value(body, 3500),
                    },
                },
            ]
        )
    if action_url:
        elements.append(
            {
                "tag": "action",
                "actions": [
                    {
                        "tag": "button",
                        "text": {"tag": "plain_text", "content": action_text},
                        "type": "primary",
                        "url": action_url,
                    }
                ],
            }
        )
    elements.append(
        {
            "tag": "note",
            "elements": [{"tag": "plain_text", "content": footer}],
        }
    )
    return {
        "config": {"wide_screen_mode": True},
        "header": {
            "template": template,
            "title": {"tag": "plain_text", "content": title},
        },
        "elements": elements,
    }


def client_from_env(config: str | None = DEFAULT_CONFIG) -> FeishuClient:
    load_env_file(config)
    return FeishuClient(
        os.getenv("FEISHU_APP_ID", ""),
        os.getenv("FEISHU_APP_SECRET", ""),
        int(os.getenv("FEISHU_TIMEOUT_SECONDS", "10")),
    )


def parse_list(value: str | None) -> list[str]:
    if not value:
        return []
    return [item.strip() for item in value.split(",") if item.strip()]


def message_id_from_result(result: dict) -> str:
    data = result.get("data") or {}
    return str(data.get("message_id") or "")


def parse_fields(values: list[str]) -> list[tuple[str, str]]:
    fields: list[tuple[str, str]] = []
    for value in values:
        if "=" not in value:
            raise FeishuError(f"Invalid --field value: {value}")
        fields.append(tuple(value.split("=", 1)))
    return fields


def mask_user_id(value: str) -> str:
    if len(value) <= 12:
        return value
    return f"{value[:8]}...{value[-6:]}"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--config", default=DEFAULT_CONFIG)
    subparsers = parser.add_subparsers(dest="command", required=True)

    subparsers.add_parser("list-chats", help="List groups that contain the app bot")

    members_parser = subparsers.add_parser(
        "list-chat-members",
        help="List members in a target group and print their Feishu IDs",
    )
    members_parser.add_argument("--chat-id", default="")
    members_parser.add_argument(
        "--member-id-type",
        default="open_id",
        choices=["open_id", "union_id", "user_id"],
    )

    send_parser = subparsers.add_parser("send", help="Send an interactive alert card")
    send_parser.add_argument("--receive-id", default="")
    send_parser.add_argument("--title", required=True)
    send_parser.add_argument("--template", default="red")
    send_parser.add_argument("--field", action="append", default=[])
    send_parser.add_argument("--body", default="")
    send_parser.add_argument("--url", default="")
    send_parser.add_argument("--action-text", default="查看详情")
    send_parser.add_argument(
        "--urgent-phone",
        action="store_true",
        help="Send phone urgent notification after the card is sent",
    )
    send_parser.add_argument(
        "--urgent-user-id",
        action="append",
        default=[],
        help="Target Feishu user ID for urgent notification; repeatable",
    )
    send_parser.add_argument(
        "--urgent-user-id-type",
        default="open_id",
        choices=["open_id", "union_id", "user_id"],
    )

    reply_parser = subparsers.add_parser("reply-text", help="Reply a plain text message to an existing Feishu message")
    reply_parser.add_argument("--message-id", required=True)
    reply_parser.add_argument("--text", required=True)

    args = parser.parse_args()
    try:
        client = client_from_env(args.config)
        if args.command == "list-chats":
            chats = client.list_chats()
            print(
                json.dumps(
                    [{"chat_id": item.get("chat_id"), "name": item.get("name")} for item in chats],
                    ensure_ascii=False,
                    indent=2,
                )
            )
            return 0

        if args.command == "list-chat-members":
            chat_id = args.chat_id or os.getenv("FEISHU_CHAT_ID", "")
            members = client.list_chat_members(chat_id, member_id_type=args.member_id_type)
            print(
                json.dumps(
                    [
                        {
                            "member_id_type": item.get("member_id_type"),
                            "member_id": item.get("member_id"),
                            "name": item.get("name"),
                        }
                        for item in members
                    ],
                    ensure_ascii=False,
                    indent=2,
                )
            )
            return 0

        if args.command == "reply-text":
            result = client.reply_text(args.message_id, args.text)
            print(
                json.dumps(
                    {
                        "code": result.get("code", 0),
                        "msg": result.get("msg", "success"),
                        "message_id": message_id_from_result(result),
                    },
                    ensure_ascii=False,
                )
            )
            return 0

        receive_id = args.receive_id or os.getenv("FEISHU_CHAT_ID", "")
        card = build_card(
            title=args.title,
            template=args.template,
            fields=parse_fields(args.field),
            body=args.body,
            action_url=args.url,
            action_text=args.action_text,
        )
        result = client.send_card(receive_id, card)
        message_id = message_id_from_result(result)
        output = {
            "code": result.get("code", 0),
            "msg": result.get("msg", "success"),
            "message_id": message_id,
        }
        if args.urgent_phone:
            users = args.urgent_user_id or parse_list(os.getenv("FEISHU_URGENT_OPEN_IDS", ""))
            urgent_result = client.urgent_message(
                message_id,
                users,
                urgent_type="phone",
                user_id_type=args.urgent_user_id_type,
            )
            output["urgent_phone"] = {
                "code": urgent_result.get("code", 0),
                "msg": urgent_result.get("msg", "success"),
                "target_users": [mask_user_id(user) for user in users],
                "invalid_user_id_list": [
                    mask_user_id(user)
                    for user in (urgent_result.get("data") or {}).get(
                        "invalid_user_id_list", []
                    )
                ],
            }
        print(json.dumps(output, ensure_ascii=False))
        return 0
    except FeishuError as error:
        print(str(error), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
