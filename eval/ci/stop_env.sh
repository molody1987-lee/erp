#!/usr/bin/env bash
# 停止 start_env.sh 启动的评测环境进程。

set -u
LOG_DIR="${LOG_DIR:-/tmp/erp-eval-ci}"

if [ -f "$LOG_DIR/pids" ]; then
  while read -r pid; do
    if [ -n "$pid" ]; then
      kill "$pid" 2>/dev/null || true
    fi
  done < "$LOG_DIR/pids"
  rm -f "$LOG_DIR/pids"
fi

echo "已停止评测环境进程"
