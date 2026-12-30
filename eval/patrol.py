#!/usr/bin/env python3
"""黄金样本巡检：定时对运行中的 erp-agent 发固定样本，验证核心诊断分支没有退化。

黄金样本 = 数据集中带 golden 标签的用例（覆盖各类根因与越界场景，共 10 条）。

用法：
    python3 eval/patrol.py --base-url http://127.0.0.1:8083
    python3 eval/patrol.py --base-url http://127.0.0.1:8083 --expect-planner rule --expect-data-source http
    ERP_PATROL_WEBHOOK="https://open.feishu.cn/open-apis/bot/v2/hook/xxx" \\
        python3 eval/patrol.py --expect-planner rule --expect-data-source http

告警通道：失败时打印 [ALERT] 到 stderr，并 POST 到 --webhook / 环境变量 ERP_PATROL_WEBHOOK；
格式由 --webhook-format 指定（feishu 默认 / generic）。

定时示例（每 10 分钟一次；失败时退出码为 1，并推送 webhook）：
    */10 * * * * cd /path/to/erp && ERP_PATROL_WEBHOOK="https://..." python3 eval/patrol.py --base-url http://127.0.0.1:8083 --expect-planner rule --expect-data-source http >> /tmp/erp-agent-patrol.log 2>&1

退出码：0 全部通过；1 有用例失败 / 连接失败 / 实际配置与期望不一致。
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import time
import urllib.error
from datetime import datetime
from pathlib import Path
from types import SimpleNamespace

sys.path.insert(0, str(Path(__file__).resolve().parent))
import alert as alert_channel
import run_baseline as rb


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="黄金样本巡检")
    parser.add_argument("--base-url", default="http://localhost:8083", help="erp-agent 地址")
    parser.add_argument("--dataset", default="eval/datasets/diagnosis-cases.jsonl", help="用例文件")
    parser.add_argument("--timeout", type=float, default=30.0, help="单条用例超时（秒）")
    parser.add_argument("--expect-planner", default="", help="期望的规划器（rule/llm），留空不校验")
    parser.add_argument("--expect-data-source", default="", help="期望的数据源（http/mcp），留空不校验")
    parser.add_argument("--report", default="eval/patrol/last.json", help="巡检报告输出路径")
    parser.add_argument("--webhook", default=os.environ.get(alert_channel.WEBHOOK_ENV, ""),
                        help="告警 webhook 地址，缺省读环境变量 ERP_PATROL_WEBHOOK")
    parser.add_argument("--webhook-format", default=os.environ.get(
                            alert_channel.WEBHOOK_FORMAT_ENV, alert_channel.DEFAULT_FORMAT),
                        choices=["feishu", "generic"], help="告警消息格式")
    return parser.parse_args()


def notify(args: argparse.Namespace, message: str) -> None:
    """输出告警并推送 webhook（未配置 webhook 时只输出到 stderr）。"""
    print(f"[ALERT] {message}", file=sys.stderr)
    if args.webhook:
        sent = alert_channel.send(args.webhook, message, args.webhook_format)
        if not sent:
            print("[WARN] 告警未能送达 webhook", file=sys.stderr)


def main() -> int:
    args = parse_args()
    dataset = Path(args.dataset)
    cases = [case for case in rb.load_cases(dataset, set())
             if "golden" in (case.get("tags") or [])]
    if not cases:
        raise SystemExit(f"数据集中没有 golden 用例：{dataset}")

    endpoint = args.base_url.rstrip("/") + "/agent/delivery-diagnoses"
    try:
        meta = rb.preflight(endpoint, args.timeout)
    except SystemExit as exc:
        notify(args, f"巡检无法连接或响应异常：{exc}")
        return 1

    mismatches = []
    if args.expect_planner and meta.get("planner") != args.expect_planner:
        mismatches.append(f"planner 期望 {args.expect_planner}，实际 {meta.get('planner')}")
    if args.expect_data_source and meta.get("dataSource") != args.expect_data_source:
        mismatches.append(f"dataSource 期望 {args.expect_data_source}，实际 {meta.get('dataSource')}")
    if mismatches:
        notify(args, "实际配置与期望不一致：" + "；".join(mismatches))
        return 1

    judge_args = SimpleNamespace(planner=meta.get("planner"), agent_mode="workflow", timeout=args.timeout)
    results: list[dict] = []
    for case in cases:
        case_id = case["case_id"]
        payload = {
            "orderNo": case.get("order_no"),
            "operatorId": 1,
            "question": case.get("question"),
        }
        started = time.perf_counter()
        body = None
        error = None
        try:
            body = rb.http_post(endpoint, payload, args.timeout)
        except urllib.error.HTTPError as exc:
            detail = exc.read().decode("utf-8", errors="replace") if exc.fp else ""
            error = f"HTTP {exc.code}: {detail}"
        except Exception as exc:
            error = f"{type(exc).__name__}: {exc}"
        elapsed_ms = int((time.perf_counter() - started) * 1000)
        if body is not None and body.get("code") not in (0, None):
            error = f'api code={body.get("code")} message={body.get("message")}'

        actual = rb.extract(body)
        verdict = rb.judge(case, actual, judge_args, elapsed_ms, error)
        results.append({
            "case_id": case_id,
            "passed": verdict["passed"],
            "failure_reason": verdict["failure_reason"],
            "actual_root_cause": actual["actual_root_cause"],
            "actual_control": actual["actual_control"],
            "duration_ms": elapsed_ms,
        })
        flag = "PASS" if verdict["passed"] else "FAIL"
        print(f"[{flag}] {case_id} root={actual['actual_root_cause']} "
              f"control={actual['actual_control']} {elapsed_ms}ms "
              f"{verdict['failure_reason'] or ''}".rstrip())

    passed = sum(1 for item in results if item["passed"])
    failed = len(results) - passed
    report = {
        "checked_at": datetime.now().isoformat(timespec="seconds"),
        "base_url": args.base_url,
        "meta": meta,
        "total": len(results),
        "passed": passed,
        "failed": failed,
        "results": results,
    }
    report_path = Path(args.report)
    report_path.parent.mkdir(parents=True, exist_ok=True)
    report_path.write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")

    print(f"patrol total={len(results)} passed={passed} failed={failed} report={report_path}")
    if failed:
        notify(args, "黄金样本巡检失败 "
               + ", ".join(item["case_id"] for item in results if not item["passed"]))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
