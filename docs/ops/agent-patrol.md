# 线上 Agent 巡检与聚合告警 Runbook

## 这是什么

线上有两类告警，共用同一个飞书 webhook（Secret `erp-agent-patrol`）：

| 告警 | 运行方式 | 说明 |
| --- | --- | --- |
| 黄金样本巡检 | K8s CronJob `erp-agent-patrol`，每 10 分钟 | 调线上 `erp-agent` 跑 `golden` 用例，任一条失败/连接异常/配置不一致就告警 |
| 聚合指标告警 | `erp-agent` Pod 内的 `audit-report` 边车，每 30 分钟 | 读审计日志 `agent-diagnosis.jsonl`，按 P0/P1 规则告警 |

**为什么聚合告警用边车而不是第二个 CronJob**：审计日志写在 `erp-agent` 容器的本地文件 `/app/logs/agent-diagnosis.jsonl`，独立 CronJob 的 Pod 读不到；边车与主容器共享同一个 `emptyDir` 卷，直接读同一份文件，不需要额外存储类。

相关文件：

- CronJob 清单：`erp-agent/k8s/erp-agent-patrol-cronjob.yaml`
- 边车定义：`erp-agent/k8s/erp-agent-deployment.yaml` 中的 `audit-report` 容器
- 脚本：`eval/patrol.py`、`eval/report.py`（依赖 `eval/alert.py`、`eval/run_baseline.py`）
- 用例：`eval/datasets/diagnosis-cases.jsonl` 中 `tags` 含 `golden` 的用例
- 部署方式：由 `.github/workflows/ci.yml` 的 `deploy` job 在部署 `erp-agent` 时自动同步 ConfigMap 并下发，**不要手工在控制台创建/修改**

## 黄金样本巡检（CronJob）

- 调度：`*/10 * * * *`（Asia/Shanghai），`concurrencyPolicy: Forbid`，单次最长 120 秒
- 镜像：`${ACR_REGISTRY}/molody1987_lee/erp-agent-eval:python3.12-slim`（CI 从 `python:3.12-slim` 同步到 ACR 的运行时镜像，避免集群直连 docker.io 超时；巡检/告警边车共用）
- 脚本挂载：ConfigMap `erp-agent-patrol-scripts`，由 CI 从仓库 `eval/` 同步
- 目标地址：`http://erp-agent`（同 namespace Service，脚本内部拼 `/agent/delivery-diagnoses`）
- 配置校验：`--expect-data-source=mcp`（生产走 MCP 网关；`--expect-planner` 暂不校验，LLM key 缺失时会自动降级规则版）

## 聚合指标告警（audit-report 边车）

- 每 30 分钟对最近 1 小时的审计记录跑一次 `eval/report.py --since-hours 1`，有告警时退出码为 1 并推送 webhook（循环不中断）
- 审计文件：主容器通过 `AGENT_AUDIT_FILE=/app/logs/agent-diagnosis.jsonl` 写入共享卷，边车只读挂载
- 统计口径：`report.py` 读取 JSONL 后按 `planner` / `control` / `rootCause` 分布、证据缺口率、工具失败率、耗时（avg/p95）、token 估算聚合

### 告警规则与处置

| 级别 | 规则（`eval/report.py`） | 含义 | 常见原因 | 处置方向 |
| --- | --- | --- | --- | --- |
| P0 | `hard_contradictions` 非空 | 证据缺口（工具失败或 `EVIDENCE_GAP`）却输出 `AUTO` | 规则/编排 bug、降级路径绕过安全门、旧版本 jar | 立即止血：回滚最近发布（`kubectl rollout undo deployment/erp-agent`）；按告警里的 `traceId` 回放定位，补单测与回归用例 |
| P1 | `evidence_gap_rate > 0.2` | 超过 20% 的诊断因证据不足无法给结论 | 下游服务异常、MCP 网关故障、测试/生产数据缺失 | 看 `failed_tools` 与下游服务健康；确认 `erp-mcp-gateway` 与 4 个下游 Pod 状态 |
| P1 | `p95_duration_ms > 10000` | P95 诊断耗时超过 10 秒 | 下游慢、LLM 超时/重试、工具串行阻塞 | 看 `avg_duration_ms` 与工具失败情况；检查 LLM 超时/重试配置与下游延迟 |
| P1 | `tool_failure_rate > 0.1` | 工具调用失败率超过 10% | 下游 5xx/超时、MCP 协议异常、路由错误 | 看 `failed_tools` 定位具体工具，再查对应下游服务日志与健康状态 |

> 阈值目前写死在 `eval/report.py` 的 `evaluate_alerts()`，调整阈值需改代码并提交（CI 会自动同步 ConfigMap 并滚动更新）。

### 排查命令

```bash
# 看边车最近几轮输出（包含汇总报表与告警）
kubectl logs deploy/erp-agent -c audit-report --tail=100

# 手动跑一次聚合（可加 --json 看结构化结果）
kubectl exec "$(kubectl get pod -l app=erp-agent -o name | head -1)" -c audit-report -- \
  python3 /scripts/report.py --file /app/logs/agent-diagnosis.jsonl --since-hours 1
kubectl exec "$(kubectl get pod -l app=erp-agent -o name | head -1)" -c audit-report -- \
  python3 /scripts/report.py --file /app/logs/agent-diagnosis.jsonl --since-hours 1 --json

# 按告警里的 traceId 回查审计记录（含证据链与结论）
kubectl exec "$(kubectl get pod -l app=erp-agent -o name | head -1)" -c audit-report -- \
  grep '"traceId":"<traceId>"' /app/logs/agent-diagnosis.jsonl

# 按订单号看最近记录
kubectl exec "$(kubectl get pod -l app=erp-agent -o name | head -1)" -c audit-report -- \
  grep '"orderNo":"<orderNo>"' /app/logs/agent-diagnosis.jsonl
```

### 紧急静默 / 恢复

- 临时停止聚合告警（不影响诊断）：临时把 Deployment 的 `AGENT_AUDIT_ENABLED` 置为 `false`（审计文件不再新增，报表为空不告警）；或清空 GitHub Secret `ERP_PATROL_WEBHOOK` 后重新部署（会跳过同步，但已存在的集群 Secret 仍保留，需要同时 `kubectl delete secret erp-agent-patrol` 才生效，下次部署会按 GitHub Secret 重建）。
- 停巡检 CronJob：`kubectl patch cronjob erp-agent-patrol -p '{"spec":{"suspend":true}}'`，恢复改为 `false`。
- 不建议直接改边车启动命令，避免集群内出现与 git 不一致的手工状态。

### 限制

- `emptyDir` 随 Pod 生命周期存在，滚动更新/重建后历史审计会清空（告警只看最近 1 小时，影响可接受）
- 当前 `replicas: 1`；若扩多副本，每个 Pod 的边车各看各的日志，告警可能重复，需要改为共享存储或日志平台
- 问题持续存在时每 30 分钟会重复告警，直到修复
- 审计文件在 Pod 内持续追加、无轮转，长期运行需关注磁盘/emptyDir 大小，后续应改为日志采集或加轮转

## 告警 webhook Secret

webhook 地址属于敏感信息，不写进仓库，由 GitHub Secret 下发：

1. 在 GitHub 仓库 `Settings → Secrets and variables → Actions` 新增 Secret：`ERP_PATROL_WEBHOOK`，值为飞书机器人地址；
2. 推送到 `test` / `release/**`（或手动触发部署 `erp-agent`），CI 的 `deploy` job 会自动执行：
   ```bash
   kubectl create secret generic erp-agent-patrol \
     --from-literal=webhook="$ERP_PATROL_WEBHOOK" \
     --dry-run=client -o yaml | kubectl apply -f -
   ```
   重复部署会自动更新 Secret，不需要手工维护集群状态；
3. 未配置该 GitHub Secret 时 CI 只打 warning 并继续部署，CronJob 和边车仍会运行（`optional: true`），但告警只会输出到容器 stderr，不会推送到群。

验证：

```bash
kubectl get secret erp-agent-patrol -o jsonpath='{.data.webhook}' | base64 -d; echo
```

仅在没有 CI 权限、需要应急时手工创建：

```bash
kubectl create secret generic erp-agent-patrol \
  --from-literal=webhook='https://open.feishu.cn/open-apis/bot/v2/hook/xxx' \
  --dry-run=client -o yaml | kubectl apply -f -
```

## 前置条件与已知限制

- 生产库需要存在 golden 用例引用的订单数据（`order_no`），否则诊断会返回 `EVIDENCE_GAP` 导致巡检失败。上线前需确认这些测试订单存在，或单独维护线上 golden 用例。
- 巡检只读下游数据，不写业务数据。
- 生产 `AGENT_DATA_SOURCE=mcp`，巡检依赖 `erp-mcp-gateway` 正常。

## 常用操作

```bash
# 查看 CronJob 与最近执行记录
kubectl get cronjob erp-agent-patrol
kubectl get jobs -l app=erp-agent-patrol

# 查看某次执行的日志
kubectl logs job/<job-name>

# 手动触发一次
kubectl create job --from=cronjob/erp-agent-patrol patrol-manual-1
kubectl logs -f job/patrol-manual-1

# 临时暂停 / 恢复
kubectl patch cronjob erp-agent-patrol -p '{"spec":{"suspend":true}}'
kubectl patch cronjob erp-agent-patrol -p '{"spec":{"suspend":false}}'

# 清理手动测试 job
kubectl delete job patrol-manual-1

# 查看聚合告警边车日志
kubectl logs deploy/erp-agent -c audit-report --tail=100

# 手动跑一次聚合报表（在边车容器内，主容器是 JRE 没有 python）
kubectl exec "$(kubectl get pod -l app=erp-agent -o name | head -1)" -c audit-report -- \
  python3 /scripts/report.py --file /app/logs/agent-diagnosis.jsonl --since-hours 1
```

## 修改巡检/告警内容

1. 改 `eval/patrol.py`、`eval/report.py`、`eval/alert.py`、`eval/run_baseline.py` 或数据集，提交到 `test` 分支；
2. CI 的 `changes` job 检测到 `eval/` 变更后会把 `erp-agent` 加入部署矩阵，自动同步 ConfigMap、重新 `kubectl apply` CronJob 并滚动更新 Deployment；
3. 在 Actions 里确认 `eval-gate` 与 `deploy` 通过，再手动触发一次 job 或看边车日志验证。

## 告警怎么处理

收到告警后：

1. 看告警内容：黄金巡检会列出失败的 `case_id`；聚合告警会给出 P0/P1 级别和指标（证据缺口率、P95 耗时、工具失败率等）；
2. 黄金巡检：`kubectl get jobs -l app=erp-agent-patrol` 找到最近失败的 job，`kubectl logs job/<name>` 看详细输出；
3. 聚合告警：`kubectl logs deploy/erp-agent -c audit-report --tail=100` 看汇总报表；必要时在边车容器里手动跑 `report.py` 查看明细；
4. 按 `eval/run_baseline.py` 的失败归因（`WRONG_ROOT_CAUSE` / `WRONG_CONTROL` / `TOOL_ERROR` / `TIMEOUT` 等）判断是代码退化、下游故障、模型/提示词变化还是数据缺失；
5. 若需紧急止血，可先 `suspend` CronJob，再修复并按 `eval/run_baseline.py --promote` 流程更新基线；
6. 修复后手动触发一次巡检 / 等边车下一轮聚合验证，再恢复 CronJob。

## 回滚

CronJob、边车定义与脚本都在 git 里：`git revert` 对应提交并重新触发部署即可；集群内不保留任何手工状态。
