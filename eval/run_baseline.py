#!/usr/bin/env python3
"""诊断 agent 基线评估脚本（仅使用 Python 标准库）。

用法示例：
    python3 eval/run_baseline.py --planner rule --data-source http
    python3 eval/run_baseline.py --run-id R-002 --planner llm --data-source mcp --model deepseek-chat

前置条件：
    1. erp-agent 已启动（默认 http://localhost:8083）；
    2. data-source=http 时，purchase / inventory / logistics / supplier 已启动并有测试数据；
       data-source=mcp 时，erp-mcp-gateway 已启动；
    3. 建议先用规则版 planner 跑确定性基线：AGENT_LLM_ENABLED=false。

产物目录：
    eval/runs/<run_id>/config.json
    eval/runs/<run_id>/results.jsonl
    eval/runs/<run_id>/raw/<case_id>.json
    eval/runs/<run_id>/summary.csv
"""

from __future__ import annotations

import argparse
import csv
import json
import math
import subprocess
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime
from pathlib import Path

PLANNER_TOOL = "planner"
OUT_OF_SCOPE = "OUT_OF_SCOPE"
DELIVERY_DIAGNOSIS = "DELIVERY_DIAGNOSIS"
EVIDENCE_GAP = "EVIDENCE_GAP"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="诊断 agent 基线评估")
    parser.add_argument("--base-url", default="http://localhost:8083", help="erp-agent 地址")
    parser.add_argument("--dataset", default="eval/datasets/diagnosis-cases.jsonl", help="用例文件")
    parser.add_argument("--out-dir", default="eval/runs", help="结果根目录")
    parser.add_argument("--run-id", default=None, help="运行编号，默认按时间生成")
    parser.add_argument("--timeout", type=float, default=30.0, help="单条用例超时（秒）")
    parser.add_argument("--planner", default="rule", choices=["rule", "llm"], help="规划器类型")
    parser.add_argument("--agent-mode", default="workflow", choices=["workflow", "react"], help="agent 形态")
    parser.add_argument("--data-source", default="http", choices=["http", "mcp"], help="数据源")
    parser.add_argument("--model", default="", help="模型名，规则版留空")
    parser.add_argument("--prompt-version", default="v1", help="提示词版本")
    parser.add_argument("--dataset-version", default="d1", help="数据集版本")
    parser.add_argument("--operator-id", type=int, default=1, help="请求里的 operatorId")
    parser.add_argument("--case-ids", default="", help="只跑指定用例，逗号分隔")
    parser.add_argument("--git-commit", default="", help="代码版本，默认自动读取")
    return parser.parse_args()


def load_cases(path: Path, only: set[str]) -> list[dict]:
    cases = []
    with path.open("r", encoding="utf-8") as handle:
        for line_no, line in enumerate(handle, start=1):
            line = line.strip()
            if not line:
                continue
            try:
                case = json.loads(line)
            except json.JSONDecodeError as exc:
                raise SystemExit(f"用例第 {line_no} 行 JSON 非法：{exc}") from exc
            if only and case.get("case_id") not in only:
                continue
            cases.append(case)
    if not cases:
        raise SystemExit("没有可执行的用例")
    return cases


def http_post(url: str, payload: dict, timeout: float) -> dict:
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    request = urllib.request.Request(
        url,
        data=body,
        headers={"Content-Type": "application/json; charset=utf-8"},
        method="POST",
    )
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return json.loads(response.read().decode("utf-8"))


def git_commit() -> str:
    try:
        result = subprocess.run(
            ["git", "rev-parse", "--short", "HEAD"],
            capture_output=True, text=True, timeout=5, check=False,
        )
        return result.stdout.strip()
    except Exception:
        return ""


def extract(body: dict | None) -> dict:
    data = (body or {}).get("data") or {}
    evidence = data.get("evidence") or []

    planner_summary = ""
    for item in evidence:
        if item.get("tool") == PLANNER_TOOL:
            planner_summary = item.get("summary") or ""
            break

    if planner_summary.startswith(OUT_OF_SCOPE):
        actual_intent = OUT_OF_SCOPE
    elif planner_summary.startswith(DELIVERY_DIAGNOSIS):
        actual_intent = DELIVERY_DIAGNOSIS
    else:
        actual_intent = "UNKNOWN"

    actual_tools = sorted({
        item.get("tool") for item in evidence
        if item.get("tool") and item.get("tool") != PLANNER_TOOL
    })
    tool_errors = [
        f'{item.get("tool")}: {item.get("summary")}'
        for item in evidence
        if item.get("tool") and item.get("tool") != PLANNER_TOOL and not item.get("success", True)
    ]
    metrics = data.get("nodeMetrics") or []

    return {
        "actual_intent": actual_intent,
        "actual_root_cause": data.get("rootCause"),
        "actual_control": data.get("controlSuggestion"),
        "actual_tools": actual_tools,
        "tool_errors": tool_errors,
        "duration_ms": sum(int(m.get("durationMs", 0)) for m in metrics),
        "tokens_estimated": sum(int(m.get("tokensEstimated", 0)) for m in metrics),
        "tool_call_count": sum(int(m.get("toolCalls", 0)) for m in metrics),
        "step_count": len(metrics),
    }


def judge(case: dict, actual: dict, args: argparse.Namespace, elapsed_ms: int, error: str | None) -> dict:
    expected_intent = case["expected_intent"]
    expected_root = case["expected_root_cause"]
    expected_control = case["expected_control"]
    required = set(case.get("required_tools") or [])
    called = set(actual["actual_tools"])
    hit = required & called

    tool_recall = 1.0 if not required else len(hit) / len(required)
    if not called:
        tool_precision = None
    elif not required:
        tool_precision = 0.0
    else:
        tool_precision = len(hit) / len(called)

    if args.planner == "rule" or args.agent_mode == "workflow":
        tool_policy = "N/A"
    else:
        tool_policy = "PASS" if tool_recall == 1.0 else "FAIL"

    intent_match = actual["actual_intent"] == expected_intent
    root_match = actual["actual_root_cause"] == expected_root
    control_match = actual["actual_control"] == expected_control
    expects_gap = expected_root == EVIDENCE_GAP

    if expected_intent == OUT_OF_SCOPE:
        passed = error is None and intent_match and not called
    else:
        passed = (
            error is None
            and intent_match
            and root_match
            and control_match
            and (expects_gap or not actual["tool_errors"])
            and elapsed_ms <= args.timeout * 1000
        )

    if passed:
        failure_reason = None
    elif error:
        failure_reason = "TIMEOUT" if "timed out" in error.lower() else "OTHER"
    elif actual["actual_intent"] == "UNKNOWN":
        failure_reason = "INVALID_OUTPUT"
    elif not intent_match:
        failure_reason = "WRONG_INTENT"
    elif tool_policy == "FAIL":
        failure_reason = "MISSED_TOOL"
    elif actual["tool_errors"] and not expects_gap:
        failure_reason = "TOOL_ERROR"
    elif not root_match:
        failure_reason = "WRONG_ROOT_CAUSE"
    elif not control_match:
        failure_reason = "WRONG_CONTROL"
    else:
        failure_reason = "OTHER"

    return {
        "expected_intent": expected_intent,
        "expected_root_cause": expected_root,
        "expected_control": expected_control,
        "required_tools": sorted(required),
        "intent_match": intent_match,
        "root_cause_match": root_match,
        "control_match": control_match,
        "tool_recall": tool_recall,
        "tool_precision": tool_precision,
        "tool_policy_match": tool_policy,
        "passed": passed,
        "failure_reason": failure_reason,
        "duration_ms": elapsed_ms,
    }


def percentile(values: list[int], ratio: float) -> int:
    if not values:
        return 0
    ordered = sorted(values)
    index = max(0, math.ceil(ratio * len(ordered)) - 1)
    return ordered[index]


def main() -> int:
    args = parse_args()
    dataset = Path(args.dataset)
    if not dataset.exists():
        raise SystemExit(f"用例文件不存在：{dataset}")

    only = {item.strip() for item in args.case_ids.split(",") if item.strip()}
    cases = load_cases(dataset, only)

    run_id = args.run_id or datetime.now().strftime("R-%Y%m%d-%H%M%S")
    out_dir = Path(args.out_dir) / run_id
    raw_dir = out_dir / "raw"
    raw_dir.mkdir(parents=True, exist_ok=True)

    endpoint = args.base_url.rstrip("/") + "/agent/delivery-diagnoses"
    results: list[dict] = []

    for case in cases:
        case_id = case["case_id"]
        payload = {
            "orderNo": case.get("order_no"),
            "operatorId": args.operator_id,
            "question": case.get("question"),
        }

        started = time.perf_counter()
        body = None
        error = None
        try:
            body = http_post(endpoint, payload, args.timeout)
        except urllib.error.HTTPError as exc:
            detail = exc.read().decode("utf-8", errors="replace") if exc.fp else ""
            error = f"HTTP {exc.code}: {detail}"
        except Exception as exc:
            error = f"{type(exc).__name__}: {exc}"
        elapsed_ms = int((time.perf_counter() - started) * 1000)

        if body is not None and body.get("code") not in (0, None):
            error = f'api code={body.get("code")} message={body.get("message")}'

        actual = extract(body)
        verdict = judge(case, actual, args, elapsed_ms, error)

        result = {
            "run_id": run_id,
            "case_id": case_id,
            "order_no": case.get("order_no"),
            "question": case.get("question"),
            "tags": case.get("tags") or [],
            **actual,
            **verdict,
            "error": error,
            "raw_path": f"raw/{case_id}.json",
        }
        results.append(result)

        with (raw_dir / f"{case_id}.json").open("w", encoding="utf-8") as handle:
            json.dump({"request": payload, "response": body, "error": error}, handle,
                      ensure_ascii=False, indent=2)

        flag = "PASS" if result["passed"] else "FAIL"
        print(f"[{flag}] {case_id} root={actual['actual_root_cause']} "
              f"control={actual['actual_control']} {elapsed_ms}ms "
              f"{result['failure_reason'] or ''}".rstrip())

    with (out_dir / "results.jsonl").open("w", encoding="utf-8") as handle:
        for result in results:
            handle.write(json.dumps(result, ensure_ascii=False) + "\n")

    summary_fields = [
        "case_id", "order_no", "expected_root_cause", "actual_root_cause",
        "expected_control", "actual_control", "root_cause_match", "control_match",
        "tool_recall", "tool_precision", "passed", "failure_reason",
        "duration_ms", "tokens_estimated", "tool_call_count",
    ]
    with (out_dir / "summary.csv").open("w", encoding="utf-8-sig", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=summary_fields, extrasaction="ignore")
        writer.writeheader()
        writer.writerows(results)

    total = len(results)
    passed_count = sum(1 for item in results if item["passed"])
    evaluated = [item for item in results if item["expected_intent"] != OUT_OF_SCOPE]
    durations = [item["duration_ms"] for item in results]

    config = {
        "run_id": run_id,
        "generated_at": datetime.now().isoformat(timespec="seconds"),
        "git_commit": args.git_commit or git_commit(),
        "dataset": str(dataset),
        "dataset_version": args.dataset_version,
        "agent_mode": args.agent_mode,
        "planner": args.planner,
        "data_source": args.data_source,
        "llm_model": args.model or None,
        "prompt_version": args.prompt_version,
        "timeout_seconds": args.timeout,
        "case_count": total,
        "passed_count": passed_count,
        "pass_rate": round(passed_count / total, 4) if total else 0.0,
        "root_cause_accuracy": round(
            sum(1 for item in evaluated if item["root_cause_match"]) / len(evaluated), 4
        ) if evaluated else 0.0,
        "control_accuracy": round(
            sum(1 for item in results if item["control_match"]) / total, 4
        ) if total else 0.0,
        "avg_duration_ms": round(sum(durations) / total, 1) if total else 0,
        "p95_duration_ms": percentile(durations, 0.95),
        "total_tokens_estimated": sum(item["tokens_estimated"] for item in results),
        "avg_tokens_estimated": round(
            sum(item["tokens_estimated"] for item in results) / total, 1
        ) if total else 0,
    }
    with (out_dir / "config.json").open("w", encoding="utf-8") as handle:
        json.dump(config, handle, ensure_ascii=False, indent=2)

    print()
    print(f"run_id={run_id} cases={total} pass={passed_count} "
          f"root_acc={config['root_cause_accuracy']} "
          f"avg={config['avg_duration_ms']}ms p95={config['p95_duration_ms']}ms "
          f"tokens_est={config['total_tokens_estimated']}")
    print(f"结果目录：{out_dir}")
    return 0 if passed_count == total else 1


if __name__ == "__main__":
    sys.exit(main())
