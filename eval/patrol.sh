#!/usr/bin/env bash
# 黄金样本定时巡检包装脚本：供 cron / launchd / systemd timer 调用。
#
# 环境变量：
#   AGENT_BASE_URL         erp-agent 地址（默认 http://127.0.0.1:8083）
#   EXPECT_PLANNER         期望的规划器（默认 rule）
#   EXPECT_DATA_SOURCE     期望的数据源（默认 http）
#   ERP_PATROL_WEBHOOK     告警 webhook（可选，飞书/钉钉机器人地址）
#
# cron 示例（每 10 分钟一次）：
#   */10 * * * * cd /path/to/erp && ERP_PATROL_WEBHOOK="https://..." eval/patrol.sh >> /tmp/erp-agent-patrol.log 2>&1

set -u
cd "$(dirname "$0")/.." || exit 1

exec python3 eval/patrol.py \
  --base-url "${AGENT_BASE_URL:-http://127.0.0.1:8083}" \
  --expect-planner "${EXPECT_PLANNER:-rule}" \
  --expect-data-source "${EXPECT_DATA_SOURCE:-http}" \
  "$@"
