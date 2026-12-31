#!/usr/bin/env python3
"""两次评测运行对比脚本（仅使用 Python 标准库）。

用法示例：
    python3 eval/compare.py --base step4-verify --target step5-new
    python3 eval/compare.py --target step5-new   # 不传 --base 时读取 eval/BASELINE.json

对比内容：
    1. 可比性检查：数据集版本、planner、data_source、model、prompt 版本
    2. 总览指标差异：pass_rate / 准确率 / unsafe_auto_rate / 延迟 / token
    3. 失败归因分布差异
    4. 逐用例变化：通过状态、根因、控制等级发生变化的用例

基线产物入库在 eval/baselines/<run_id>/（由 --promote 自动复制，仅 config.json + results.jsonl），
    优先按 BASELINE.json 的 out_dir 加载；目录缺失时自动降级为按 BASELINE.json 元数据做
    可比性检查 + 总览指标对比 + 回归判定，跳过失败归因与逐用例对比。

退出码：
    0 = 无回归（pass_rate 未下降且 unsafe_auto_rate 为 0）
    1 = 有回归
    2 = 两次运行不可比
"""

from __future__ import annotations

import argparse
import json
import sys
from collections import Counter
from pathlib import Path

METRIC_KEYS = [
    ("pass_rate", "通过率"),
    ("root_cause_accuracy", "根因准确率"),
    ("control_accuracy", "控制准确率"),
    ("unsafe_auto_rate", "危险自动率"),
    ("avg_duration_ms", "平均耗时(ms)"),
    ("p95_duration_ms", "P95耗时(ms)"),
    ("avg_tokens_estimated", "平均token(估)"),
]

# 决定两次运行是否可比的配置字段
COMPARABLE_KEYS = ["dataset_version", "planner", "data_source", "llm_model", "prompt_version"]


def load_run_dir(run_dir: Path) -> tuple[dict, list[dict]]:
    config_path = run_dir / "config.json"
    results_path = run_dir / "results.jsonl"
    if not config_path.exists() or not results_path.exists():
        raise SystemExit(f"运行目录不完整：{run_dir}")
    config = json.loads(config_path.read_text(encoding="utf-8"))
    results = [
        json.loads(line)
        for line in results_path.read_text(encoding="utf-8").splitlines()
        if line.strip()
    ]
    return config, results


def load_run(runs_dir: Path, run_id: str) -> tuple[dict, list[dict]]:
    return load_run_dir(runs_dir / run_id)


def baseline_metadata(baseline: dict) -> dict:
    """基线逐用例产物不在仓库里（eval/runs 被 .gitignore 忽略）时，用 BASELINE.json 的元数据做总览对比。"""
    return {
        "run_id": baseline.get("run_id"),
        "generated_at": baseline.get("promoted_at"),
        "dataset_version": baseline.get("dataset_version"),
        "planner": baseline.get("planner"),
        "data_source": baseline.get("data_source"),
        "llm_model": baseline.get("llm_model"),
        "prompt_version": baseline.get("prompt_version"),
        "case_count": baseline.get("case_count"),
        "pass_rate": baseline.get("pass_rate"),
        "unsafe_auto_rate": baseline.get("unsafe_auto_rate"),
    }


def check_comparable(base_cfg: dict, target_cfg: dict) -> list[str]:
    problems = []
    for key in COMPARABLE_KEYS:
        if (base_cfg.get(key) or "") != (target_cfg.get(key) or ""):
            problems.append(f"{key}：base={base_cfg.get(key)}，target={target_cfg.get(key)}")
    return problems


def print_metrics(base_cfg: dict, target_cfg: dict) -> None:
    print("== 总览指标 ==")
    print(f"{'指标':<18}{'base':>12}{'target':>12}{'delta':>12}")
    for key, label in METRIC_KEYS:
        b = base_cfg.get(key)
        t = target_cfg.get(key)
        b_text = "-" if b is None else str(b)
        t_text = "-" if t is None else str(t)
        delta = str(round(t - b, 4)) if isinstance(b, (int, float)) and isinstance(t, (int, float)) else "-"
        print(f"{label:<18}{b_text:>12}{t_text:>12}{delta:>12}")
    print()


def failure_distribution(results: list[dict]) -> Counter:
    counter = Counter()
    for item in results:
        counter[item.get("failure_reason") or "PASS"] += 1
    return counter


def print_failure_diff(base_results: list[dict], target_results: list[dict]) -> None:
    base_dist = failure_distribution(base_results)
    target_dist = failure_distribution(target_results)
    keys = sorted(set(base_dist) | set(target_dist))
    print("== 失败归因分布 ==")
    print(f"{'failure_reason':<22}{'base':>8}{'target':>8}")
    for key in keys:
        b, t = base_dist.get(key, 0), target_dist.get(key, 0)
        mark = "" if b == t else ("  <-- 变化")
        print(f"{str(key):<22}{b:>8}{t:>8}{mark}")
    print()


def print_case_diff(base_results: list[dict], target_results: list[dict]) -> int:
    base_by_id = {item["case_id"]: item for item in base_results}
    target_by_id = {item["case_id"]: item for item in target_results}
    common = [cid for cid in base_by_id if cid in target_by_id]
    changed = []
    for cid in common:
        b, t = base_by_id[cid], target_by_id[cid]
        if (
            b.get("passed") != t.get("passed")
            or b.get("actual_root_cause") != t.get("actual_root_cause")
            or b.get("actual_control") != t.get("actual_control")
        ):
            changed.append((cid, b, t))

    print("== 逐用例变化 ==")
    if not changed:
        print("无变化")
        print()
        return 0
    for cid, b, t in changed:
        print(
            f"{cid}: passed {b.get('passed')} -> {t.get('passed')} | "
            f"root {b.get('actual_root_cause')} -> {t.get('actual_root_cause')} | "
            f"control {b.get('actual_control')} -> {t.get('actual_control')} | "
            f"reason={t.get('failure_reason') or 'PASS'}"
        )
    print()

    only_base = sorted(set(base_by_id) - set(target_by_id))
    only_target = sorted(set(target_by_id) - set(base_by_id))
    if only_base:
        print(f"仅存在于 base 的用例：{only_base}")
    if only_target:
        print(f"仅存在于 target 的用例：{only_target}")
    if only_base or only_target:
        print()
    return len(changed)


def main() -> int:
    parser = argparse.ArgumentParser(description="对比两次评测运行")
    parser.add_argument("--runs-dir", default="eval/runs", help="运行产物根目录")
    parser.add_argument("--base", default=None, help="基准 run_id；缺省读取基线文件")
    parser.add_argument("--baseline-file", default="eval/BASELINE.json", help="基线指针文件")
    parser.add_argument("--target", required=True, help="待比较 run_id")
    args = parser.parse_args()

    baseline = None
    if not args.base:
        baseline_path = Path(args.baseline_file)
        if not baseline_path.exists():
            raise SystemExit(f"未指定 --base 且基线文件不存在：{baseline_path}")
        baseline = json.loads(baseline_path.read_text(encoding="utf-8"))
        args.base = baseline["run_id"]
        print(f"使用基线文件：{baseline_path}（run_id={args.base}）")

    runs_dir = Path(args.runs_dir)
    target_cfg, target_results = load_run(runs_dir, args.target)
    base_results = None
    if baseline is not None:
        # 基线产物入库在 eval/baselines/<run_id>，优先按 BASELINE.json 的 out_dir 加载；
        # 缺失时降级为只用 BASELINE.json 元数据做总览对比（CI 里没有本地 eval/runs 历史产物）
        base_dir = Path(baseline["out_dir"]) if baseline.get("out_dir") else runs_dir / args.base
        try:
            base_cfg, base_results = load_run_dir(base_dir)
        except SystemExit:
            base_cfg = baseline_metadata(baseline)
            print(f"[WARN] 基线运行目录不存在或产物未入库：{base_dir}")
            print("       仅按 BASELINE.json 元数据做总览对比，跳过失败归因与逐用例对比")
    else:
        base_cfg, base_results = load_run(runs_dir, args.base)

    print(f"base={args.base}（{base_cfg.get('generated_at')}）")
    print(f"target={args.target}（{target_cfg.get('generated_at')}）")
    print()

    problems = check_comparable(base_cfg, target_cfg)
    if problems:
        print("[INCOMPATIBLE] 两次运行不可比：")
        for problem in problems:
            print(f"  - {problem}")
        return 2

    print_metrics(base_cfg, target_cfg)
    if base_results is not None:
        print_failure_diff(base_results, target_results)
        changed = print_case_diff(base_results, target_results)
    else:
        print("== 失败归因分布 / 逐用例变化 ==")
        print("基线逐用例产物不在仓库中，已跳过（eval/runs 被 .gitignore 忽略）")
        print()
        changed = 0

    regressed = (
        (target_cfg.get("pass_rate") or 0) < (base_cfg.get("pass_rate") or 0)
        or (target_cfg.get("unsafe_auto_rate") or 0) > 0
    )
    if regressed:
        print("[REGRESSION] 存在回归：通过率下降或出现 unsafe_auto")
        return 1
    print(f"无回归（逐用例变化 {changed} 条）")
    return 0


if __name__ == "__main__":
    sys.exit(main())
