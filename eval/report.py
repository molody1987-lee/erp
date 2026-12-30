#!/usr/bin/env python3
"""线上诊断审计聚合报表（仅使用 Python 标准库）。

从 logs/agent-diagnosis.jsonl 聚合出运行期指标与告警判断。

用法示例：
    python3 eval/report.py                      # 汇总全部记录
    python3 eval/report.py --since-hours 24     # 只看最近 24 小时
    python3 eval/report.py --json               # 输出 JSON

退出码：
    0 = 无 P0/P1 告警
    1 = 存在 P0 或 P1 告警
"""

from __future__ import annotations

import argparse
import json
import math
import os
import sys
from collections import Counter
from datetime import datetime, timedelta, timezone
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import alert as alert_channel

EVIDENCE_GAP = "EVIDENCE_GAP"
PLANNER_TOOL = "planner"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="诊断审计聚合报表")
    parser.add_argument("--file", default="logs/agent-diagnosis.jsonl", help="审计 JSONL 文件")
    parser.add_argument("--since-hours", type=float, default=0,
                        help="只统计最近 N 小时，0 表示全部")
    parser.add_argument("--json", action="store_true", help="输出 JSON 格式")
    parser.add_argument("--webhook", default=os.environ.get(alert_channel.WEBHOOK_ENV, ""),
                        help="告警 webhook 地址，缺省读环境变量 ERP_PATROL_WEBHOOK")
    parser.add_argument("--webhook-format", default=os.environ.get(
                            alert_channel.WEBHOOK_FORMAT_ENV, alert_channel.DEFAULT_FORMAT),
                        choices=["feishu", "generic"], help="告警消息格式")
    return parser.parse_args()


def parse_ts(value: str | None) -> datetime | None:
    if not value:
        return None
    try:
        return datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError:
        return None


def load_records(path: Path, since_hours: float) -> list[dict]:
    if not path.exists():
        raise SystemExit(f"审计文件不存在：{path}")
    cutoff = None
    if since_hours > 0:
        cutoff = datetime.now(timezone.utc) - timedelta(hours=since_hours)
    records = []
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line:
            continue
        try:
            record = json.loads(line)
        except json.JSONDecodeError:
            continue
        if cutoff is not None:
            ts = parse_ts(record.get("timestamp"))
            if ts is None or ts < cutoff:
                continue
        records.append(record)
    return records


def percentile(values: list[int], ratio: float) -> int:
    if not values:
        return 0
    ordered = sorted(values)
    index = max(0, math.ceil(ratio * len(ordered)) - 1)
    return ordered[index]


def tool_evidence(record: dict) -> list[dict]:
    """非 planner 的 evidence 条目（即真实工具调用）。"""
    return [
        item for item in (record.get("evidence") or [])
        if item.get("tool") and item.get("tool") != PLANNER_TOOL
    ]


def has_tool_error(record: dict) -> bool:
    return any(not item.get("success", True) for item in tool_evidence(record))


def summarize(records: list[dict]) -> dict:
    total = len(records)
    controls = Counter(record.get("control") or "UNKNOWN" for record in records)
    root_causes = Counter(record.get("rootCause") or "UNKNOWN" for record in records)
    planners = Counter(record.get("planner") or "UNKNOWN" for record in records)

    tool_calls = 0
    tool_failures = 0
    failed_tools = Counter()
    evidence_gap_count = 0
    hard_contradictions = []   # 证据缺口却判 AUTO，按设计不可能出现

    for record in records:
        items = tool_evidence(record)
        tool_calls += len(items)
        for item in items:
            if not item.get("success", True):
                tool_failures += 1
                failed_tools[item.get("tool")] += 1

        gap = record.get("rootCause") == EVIDENCE_GAP or has_tool_error(record)
        if gap:
            evidence_gap_count += 1
            if record.get("control") == "AUTO":
                hard_contradictions.append(record.get("traceId"))

    durations = [int(record.get("durationMs") or 0) for record in records]
    tokens = [int(record.get("tokensEstimated") or 0) for record in records]

    return {
        "total": total,
        "time_range": [
            records[0].get("timestamp") if records else None,
            records[-1].get("timestamp") if records else None,
        ],
        "control_distribution": dict(controls),
        "root_cause_distribution": dict(root_causes),
        "planner_distribution": dict(planners),
        "evidence_gap_count": evidence_gap_count,
        "evidence_gap_rate": round(evidence_gap_count / total, 4) if total else 0.0,
        "tool_calls": tool_calls,
        "tool_failures": tool_failures,
        "tool_failure_rate": round(tool_failures / tool_calls, 4) if tool_calls else 0.0,
        "failed_tools": dict(failed_tools),
        "avg_tool_calls": round(tool_calls / total, 2) if total else 0.0,
        "avg_duration_ms": round(sum(durations) / total, 1) if total else 0,
        "p95_duration_ms": percentile(durations, 0.95),
        "avg_tokens_estimated": round(sum(tokens) / total, 1) if total else 0,
        "hard_contradictions": hard_contradictions,
    }


def evaluate_alerts(summary: dict) -> list[tuple[str, str]]:
    alerts: list[tuple[str, str]] = []
    if summary["hard_contradictions"]:
        alerts.append(("P0", f"证据缺口却判 AUTO：{summary['hard_contradictions']}"))
    if summary["evidence_gap_rate"] > 0.2:
        alerts.append(("P1", f"证据缺口率过高：{summary['evidence_gap_rate']}"))
    if summary["p95_duration_ms"] > 10000:
        alerts.append(("P1", f"P95 耗时过高：{summary['p95_duration_ms']}ms"))
    if summary["tool_failure_rate"] > 0.1:
        alerts.append(("P1", f"工具失败率过高：{summary['tool_failure_rate']}"))
    return alerts


def print_text(summary: dict, alerts: list[tuple[str, str]]) -> None:
    print("== 诊断审计汇总 ==")
    print(f"记录数：{summary['total']}")
    print(f"时间范围：{summary['time_range'][0]} ~ {summary['time_range'][1]}")
    print(f"planner 分布：{summary['planner_distribution']}")
    print(f"控制等级分布：{summary['control_distribution']}")
    print(f"根因分布：{summary['root_cause_distribution']}")
    print(f"证据缺口率：{summary['evidence_gap_rate']}（{summary['evidence_gap_count']} 条）")
    print(f"工具调用：{summary['tool_calls']} 次，失败 {summary['tool_failures']} 次"
          f"（失败率 {summary['tool_failure_rate']}），失败工具：{summary['failed_tools']}")
    print(f"平均工具调用数：{summary['avg_tool_calls']}")
    print(f"耗时：平均 {summary['avg_duration_ms']}ms，P95 {summary['p95_duration_ms']}ms")
    print(f"平均 token（估）：{summary['avg_tokens_estimated']}")
    print()
    if alerts:
        for level, message in alerts:
            print(f"[{level}] {message}")
    else:
        print("无告警")


def main() -> int:
    args = parse_args()
    records = load_records(Path(args.file), args.since_hours)
    summary = summarize(records)
    alerts = evaluate_alerts(summary)

    if args.json:
        print(json.dumps({"summary": summary, "alerts": [
            {"level": level, "message": message} for level, message in alerts]},
            ensure_ascii=False, indent=2))
    else:
        print_text(summary, alerts)

    if alerts and args.webhook:
        lines = [f"[{level}] {message}" for level, message in alerts]
        alert_channel.send(args.webhook,
                           "erp-agent 审计告警：\n" + "\n".join(lines), args.webhook_format)
    return 1 if alerts else 0


if __name__ == "__main__":
    sys.exit(main())
