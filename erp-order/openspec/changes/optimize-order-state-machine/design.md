# Design

## Context

现有实现要点（决定本设计的约束）：

- 状态守卫集中在聚合根 `SalesOrderEntity` 的行为方法内，非法状态抛 `SalesOrderStatusException`，由 `GlobalExceptionHandler` 统一映射为 409（无需改动异常映射）。
- 库存预留采用 Inventory-first 编排：`ConfirmSalesOrderHandler`（事务外调 `InventoryPort.reserve`）→ `ConfirmSalesOrderTransaction`（独立 Bean，事务内 reload 聚合、写 `reservationNo`、落状态）。独立 Transaction Bean 是为遵守 AGENTS §6.3（远程调用不进本地事务）与 §6.4（避免自调用导致 @Transactional 代理失效）。
- 并发安全依赖 MyBatis-Plus `@Version` 乐观锁 + 聚合状态守卫。
- 查询侧 `SalesOrderView` 目前不含任何流转审计字段；分页 `status` 筛选是字符串等值匹配（PO.status）。
- `schema.sql` 使用 `CREATE TABLE IF NOT EXISTS` + `spring.sql.init.mode=always`：脚本只会建新表，**不会**修改已存在的表。
- `openspec/specs/` 下尚无主规格，本变更的 delta spec 将建立 `sales-order` 能力。

动机与范围见 proposal.md，行为契约见 specs/sales-order/spec.md。

## Goals / Non-Goals

**Goals:**

- 六状态严格状态机（创建/待支付/已支付/已发货/已签收/已取消），所有流转守卫收敛在聚合根，单一守卫点。
- 复用现有分层、CQRS、事务编排模式，改动面最小化：新增 pay/ship/sign 沿用 submit/cancel 的命令-Handler 模式。
- 库存预留时机从「确认」平移到「标记已支付」，保留 Inventory-first 与超时释放兜底。

**Non-Goals:**

- 支付/退款集成、出库与库存实际扣减（后续迭代对接 erp-inventory 出库）。
- 系统自动触发流转（支付回调、物流回调）——本期全部人工操作（已确认）。
- 存量数据迁移脚本（已确认无存量数据）。
- 批量状态操作、状态历史表。

## Decisions

### D1：状态枚举与存储格式

`SalesOrderStatus` 枚举重构为 `CREATED / PENDING_PAYMENT / PAID / SHIPPED / SIGNED / CANCELLED`，对应业务名称 创建/待支付/已支付/已发货/已签收/已取消。`status` 列保持 `VARCHAR(20)` 存枚举名（`PENDING_PAYMENT` 共 15 字符，容量足够），沿用现有字符串约定。

备选：整型状态码 + 字典表——拒绝：破坏现有字符串约定，可读性下降，收益有限。

### D2：流转守卫全部收敛在聚合根

`SalesOrderEntity` 行为方法调整：

- `submit()`：CREATED → PENDING_PAYMENT（语义从「提交审批」改为「提交订单进入待支付」）
- `pay()`：PENDING_PAYMENT → PAID（新增）
- `ship()`：PAID → SHIPPED（新增）
- `sign()`：SHIPPED → SIGNED（新增）
- `cancel()`：CREATED / PENDING_PAYMENT / PAID → CANCELLED（守卫收紧）
- `modify()` / `delete()`：仅 CREATED（不变）
- 删除 `confirm()`

状态不符抛 `SalesOrderStatusException` → 既有 409 映射。

备选：独立 StateMachine/转换表类——拒绝：六状态线性流转 + 两个取消支路，表驱动属过度设计，且会稀释聚合封装。

### D3：审计字段增减

- 删除 `confirmBy/confirmAt`（领域、PO、schema.sql 三处同步）。
- 新增 `payBy/payAt`、`shipBy/shipAt`、`signBy/signAt`；`submitBy/submitAt`、`cancelBy/cancelAt` 保留。
- `SalesOrderEntity.reconstruct` 签名随之调整，`SalesOrderRepositoryImpl.findById` 同步；MapStruct `toPO` 按字段名自动映射，实体与 PO 字段对齐即可，转换器代码不变。

### D4：submit 语义复用

submit 端点/命令保留，语义改为「提交订单进入待支付」，复用 `submit_by/submit_at` 列。

备选：删除 submit、创建即进入待支付——拒绝：需求方明确「创建」是独立状态，需要一个显式动作进入待支付。

### D5：库存预留时机平移到 pay

预留从 confirm 移至 pay，编排在 confirm 模式基础上增加状态预检：

`PaySalesOrderHandler`（先读状态：非 PENDING_PAYMENT 直接抛 `SalesOrderStatusException` → 409，不触碰库存；通过后在事务外调 `InventoryPort.reserve`，Inventory-first）→ `PaySalesOrderTransaction`（独立 Bean，事务内 reload 聚合、`setReservationNo`、`pay()`；聚合守卫保留，与乐观锁共同兜底并发）。

预检理由：保证规格场景「非待支付状态支付 → 409」可兑现——若先预留再守卫，库存服务不可用时客户端会先收到下游错误而非 409，且被拒绝的订单会留下只能靠超时释放的幽灵预留。预检只兜常见路径，事务内守卫仍是权威守卫（并发下预检通过后订单仍可能被并发取消，此时 409 与超时释放兜底，与 confirm 既有模式一致）。

预留失败抛 `InventoryOperationException`，由 `GlobalExceptionHandler` 新增映射为 502（code 50201）——现有 409 映射不适用（不是状态冲突）。

理由：待支付订单不应占用库存；已支付后才为发货做准备；发货时必须有已锁定的库存作保障。

备选：submit 时预留（未付款即占库存——拒绝）；ship 时预留（付款后可能无货、发货失败——拒绝）。

沿用 confirm 的兜底：预留成功但本地事务失败时，reservation 由库存侧 `expire_at` 超时自动释放，无需补偿。

### D6：取消与库存释放

`CancelSalesOrderHandler` 结构不变：事务内 cancel 返回 `reservationNo`，事务外 `release`（失败仅记日志，库存侧超时兜底）。领域守卫改为允许 CREATED/PENDING_PAYMENT/PAID：PAID 取消会释放预留；SHIPPED/SIGNED 拒绝。已支付订单取消的退款为线下流程，系统不建模。

### D7：端点与命令变更

- 新增 `POST /api/sales-orders/{id}/pay`、`/{id}/ship`、`/{id}/sign`，body 为 `{ operatorId }`（与现有 submit/cancel 一致）。
- pay 需要独立 Transaction Bean（含远程调用）；ship/sign 无远程调用，单个 `@Transactional` Handler 即可（同 `SubmitSalesOrderHandler` 模式）。
- **BREAKING**：删除 `POST /api/sales-orders/{id}/confirm` 及 `ConfirmSalesOrderCommand/Handler/Transaction/Request`。

### D8：查询读模型

- `SalesOrderView` 增加提交/支付/发货/签收/取消的操作人与时间审计字段（满足规格「订单详情查询」），`SalesOrderQueryRepositoryImpl.findById` 映射补充。
- `SalesOrderListItemView` 维持轻量结构不变；分页 `status` 筛选为字符串匹配，仅取值集合变为六个新枚举名，查询实现无需改动。

### D9：数据库脚本

`schema.sql`：删除 `confirm_by/confirm_at`，新增 `pay_by/pay_at`、`ship_by/ship_at`、`sign_by/sign_at`。因 `CREATE TABLE IF NOT EXISTS` 不修改已存在表，开发环境需 `DROP TABLE t_sales_order` 后重启重建（或手工 ALTER）。不提供迁移脚本（已确认无存量数据）。

### D10：测试策略

- 领域：`SalesOrderEntity` 状态机测试重写——每个合法流转 + 非法流转矩阵（跳级、回退、重复、终态）。
- 应用：`PaySalesOrderHandler`（Mockito：预留成功/失败、预留失败状态保持 PENDING_PAYMENT、非待支付状态预检直接 409 且不调用 `InventoryPort.reserve`）、ship/sign/cancel Handler；删除 confirm 相关测试。
- 接口/集成：新端点状态矩阵（200/409/404）。
- `ArchitectureTest`：现有断言引用的类均保留，无需修改；新 Handler 自动落入既有规则扫描。

## Risks / Trade-offs

- [预留成功但支付事务失败] → 订单停留 PENDING_PAYMENT 可重试；reservation 由库存侧超时自动释放（沿用 confirm 既有兜底，无新增补偿逻辑）。
- [PAID 取消时释放库存失败] → 释放失败仅记日志 + 库存侧超时释放兜底，与现状一致。
- [已支付取消无退款闭环] → 退款线下处理，已在规格中明确，避免本期引入应收/退款域。
- [并发 pay/ship/cancel 同一订单] → 乐观锁 + 聚合状态守卫双保险；冲突抛 DomainException → 40902。
- [开发环境旧表结构残留] → 启动不会自动 ALTER，任务中明确「删表重建」步骤，避免 `Unknown column` 之类迷惑性问题。
- [对外破坏性变更] → confirm 端点删除与状态取值变化是 BREAKING；当前仓库内无其他消费者，Feign 下游 erp-inventory 不消费订单状态，影响面可控。

## Migration Plan

无存量数据，部署步骤：

1. 合并代码与 `schema.sql` 变更。
2. 开发环境重建 `t_sales_order` 表（`DROP TABLE t_sales_order;` 后重启，`spring.sql.init.mode=always` 自动建表）。
3. 冒烟验证：创建 → 提交 → 标记已支付（触发库存预留）→ 发货 → 签收 全链路；以及非法流转返回 409。

回滚：git revert 变更 + 删表重建（无数据可迁移）。

## Open Questions

无——关键决策（取消范围、人工触发、无存量数据、完全替换审批流）均已与需求方确认。
