#!/usr/bin/env bash
# 启动评测所需环境：4 个下游服务 + 规则版 agent（8083）+ 故障注入 agent（8183）。
#
# 前置条件：MySQL 已就绪，5 个服务的可执行 jar 已构建（mvn -Pfast -f <svc>/pom.xml package）。
#
# 环境变量：
#   DB_HOST       MySQL 地址（默认 127.0.0.1）
#   DB_USERNAME   MySQL 用户名（默认 root）
#   DB_PASSWORD   MySQL 密码（默认空）
#   LOG_DIR       日志与 pid 目录（默认 /tmp/erp-eval-ci）

set -euo pipefail
cd "$(dirname "$0")/../.."

DB_HOST="${DB_HOST:-127.0.0.1}"
DB_USERNAME="${DB_USERNAME:-root}"
DB_PASSWORD="${DB_PASSWORD:-}"
LOG_DIR="${LOG_DIR:-/tmp/erp-eval-ci}"
FAULT_INJECTION="PO-105:LOGISTICS;PO-109:WAREHOUSE_OPERATION;PO-003:LOGISTICS+SUPPLIER;PO-104:ALL"

mkdir -p "$LOG_DIR"
: > "$LOG_DIR/pids"

jar_of() {
  local svc="$1"
  local jar
  jar=$(ls "$svc/$svc-starter/target/"*.jar 2>/dev/null \
        | grep -v -- '-plain.jar' | grep -v -- '-sources.jar' | head -1 || true)
  if [ -z "$jar" ]; then
    echo "未找到 $svc 的可执行 jar，请先构建：mvn -B -Pfast -f $svc/pom.xml package" >&2
    exit 1
  fi
  echo "$jar"
}

start_downstream() {
  local svc="$1" schema="$2"
  local url="jdbc:mysql://${DB_HOST}:3306/${schema}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
  SPRING_DATASOURCE_URL="$url" \
  SPRING_DATASOURCE_USERNAME="$DB_USERNAME" \
  SPRING_DATASOURCE_PASSWORD="$DB_PASSWORD" \
    nohup java -jar "$(jar_of "$svc")" > "$LOG_DIR/$svc.log" 2>&1 &
  echo $! >> "$LOG_DIR/pids"
}

start_agent() {
  local name="$1" port="$2" fault="$3"
  SERVER_PORT="$port" \
  AGENT_DATA_SOURCE=http \
  AGENT_LLM_ENABLED=false \
  AGENT_AUDIT_ENABLED=false \
  ERP_AGENT_FAULT_INJECTION="$fault" \
    nohup java -jar "$(jar_of erp-agent)" > "$LOG_DIR/$name.log" 2>&1 &
  echo $! >> "$LOG_DIR/pids"
}

wait_for() {
  local name="$1" url="$2"
  for _ in $(seq 1 60); do
    if curl -fsS --max-time 2 "$url" 2>/dev/null | grep -q '"status":"UP"'; then
      echo "[ready] $name"
      return 0
    fi
    sleep 2
  done
  echo "[error] $name 未就绪（$url），日志尾部：" >&2
  tail -60 "$LOG_DIR/$name.log" >&2 || true
  return 1
}

start_downstream erp-purchase  erp_purchase
start_downstream erp-inventory erp_inventory
start_downstream erp-logistics erp_logistics
start_downstream erp-supplier  erp_supplier
start_agent erp-agent       8083 ""
start_agent erp-agent-fault 8183 "$FAULT_INJECTION"

wait_for erp-purchase      http://127.0.0.1:8080/purchase/actuator/health/readiness
wait_for erp-inventory     http://127.0.0.1:8082/inventory/actuator/health/readiness
wait_for erp-logistics     http://127.0.0.1:8084/logistics/actuator/health/readiness
wait_for erp-supplier      http://127.0.0.1:8085/supplier/actuator/health/readiness
wait_for erp-agent         http://127.0.0.1:8083/agent/actuator/health/readiness
wait_for erp-agent-fault   http://127.0.0.1:8183/agent/actuator/health/readiness

echo "评测环境就绪，日志目录：$LOG_DIR"
