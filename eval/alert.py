#!/usr/bin/env python3
"""告警通道：把巡检 / 报表的告警消息推送到 webhook（仅使用 Python 标准库）。

支持格式：
    feishu  = {"msgtype": "text", "text": {"content": "..."}}   （飞书、钉钉机器人）
    generic = {"text": "..."}                                   （通用 webhook）

发送失败只打印警告，不抛异常，避免告警通道本身影响主流程。
"""

from __future__ import annotations

import json
import sys
import urllib.request

WEBHOOK_ENV = "ERP_PATROL_WEBHOOK"
WEBHOOK_FORMAT_ENV = "ERP_PATROL_WEBHOOK_FORMAT"
DEFAULT_FORMAT = "feishu"


def build_payload(message: str, fmt: str) -> dict:
    if fmt == "generic":
        return {"text": message}
    return {"msgtype": "text", "text": {"content": message}}


def send(webhook: str, message: str, fmt: str = DEFAULT_FORMAT, timeout: float = 5.0) -> bool:
    """发送告警；成功返回 True，失败返回 False（不抛异常）。"""
    if not webhook:
        return False
    payload = build_payload(message, fmt)
    request = urllib.request.Request(
        webhook,
        data=json.dumps(payload, ensure_ascii=False).encode("utf-8"),
        headers={"Content-Type": "application/json; charset=utf-8"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            body = response.read().decode("utf-8", errors="replace")
        # 飞书/钉钉在 HTTP 200 时也可能返回业务错误码（如关键词不匹配），需要检查响应体
        try:
            result = json.loads(body) if body else {}
        except json.JSONDecodeError:
            result = {}
        if isinstance(result, dict):
            code = result.get("code", result.get("StatusCode"))
            if code not in (None, 0):
                message_text = result.get("msg", result.get("StatusMessage", body))
                print(f"[WARN] 告警被 webhook 拒绝：code={code} msg={message_text}", file=sys.stderr)
                return False
        return True
    except Exception as exc:  # noqa: BLE001 - 告警通道失败不得影响主流程
        print(f"[WARN] 告警发送失败：{exc}", file=sys.stderr)
        return False
