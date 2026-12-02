# Tasks

## 1. 领域层：状态机重构

- [x] 1.1 重构 `SalesOrderStatus` 枚举为 `CREATED/PENDING_PAYMENT/PAID/SHIPPED/SIGNED/CANCELLED`，更新 javadoc 状态流转图 — 验证：`mvn -f erp-order/pom.xml -pl erp-order-domain compile` 通过
- [x] 1.2 重写 `SalesOrderEntity`：`submit()` 语义改为 CREATED→PENDING_PAYMENT；删除 `confirm()` 与 confirmBy/confirmAt；新增 `pay()/ship()/sign()`（含状态守卫与 payBy/payAt、shipBy/shipAt、signBy/signAt 审计）；`cancel()` 守卫改为仅 CREATED/PENDING_PAYMENT/PAID；`modify()/delete()` 仅 CREATED；`reconstruct()` 签名同步 — 验证：`mvn -f erp-order/pom.xml -pl erp-order-domain compile` 通过
- [x] 1.3 新增领域状态机测试（`erp-order-domain/src/test`）：每个合法流转断言目标状态与审计字段；非法流转矩阵（跳级/回退/重复取消/终态操作）断言抛 `SalesOrderStatusException` — 验证：`mvn -f erp-order/pom.xml -pl erp-order-domain test` 通过（22 个测试）

## 2. 应用层：命令与编排

- [x] 2.1 删除 `ConfirmSalesOrderCommand/Handler/Transaction` — 验证：`mvn -f erp-order/pom.xml -Pfast clean package` 通过，代码库无残留引用（grep ConfirmSalesOrder 无结果）
- [x] 2.2 新增 `PaySalesOrderCommand/Handler/Transaction`：Inventory-first 编排（事务外 `InventoryPort.reserve` → 事务内 reload + setReservationNo + `pay()`），预留失败订单保持 PENDING_PAYMENT — 验证：`mvn -f erp-order/pom.xml -pl erp-order-application compile` 通过
- [x] 2.3 新增 `ShipSalesOrderCommand/Handler`、`SignSalesOrderCommand/Handler`（单个 `@Transactional` Handler，模式同 `SubmitSalesOrderHandler`）— 验证：`mvn -f erp-order/pom.xml -pl erp-order-application compile` 通过
- [x] 2.4 新增写侧 Handler Mockito 测试（`erp-order-application/src/test`）：pay 预留成功/失败路径（失败时状态不变）、ship/sign/cancel 守卫与审计字段断言 — 验证：`mvn -f erp-order/pom.xml -pl erp-order-application test` 通过

- [x] 2.5 `PaySalesOrderHandler` 增加状态预检：reserve 前非 PENDING_PAYMENT 直接抛 `SalesOrderStatusException`（409），不调用 `InventoryPort`；同步补充 Mockito 测试（非待支付状态 pay → 409 且 `InventoryPort.reserve` 从未被调用） — 验证：`mvn -f erp-order/pom.xml -pl erp-order-application test` 通过

## 3. 基础设施：持久化与查询

- [x] 3.1 `SalesOrderPO`：confirmBy/confirmAt 替换为 payBy/payAt、shipBy/shipAt、signBy/signAt — 验证：`mvn -f erp-order/pom.xml -pl erp-order-infrastructure compile` 通过
- [x] 3.2 `SalesOrderRepositoryImpl.findById`：`reconstruct()` 调用参数与 PO 新字段对齐 — 验证：`mvn -f erp-order/pom.xml -pl erp-order-infrastructure compile` 通过
- [x] 3.3 `SalesOrderView` 增加提交/支付/发货/签收/取消的操作人与时间字段，`SalesOrderQueryRepositoryImpl.findById` 映射补充 — 验证：`mvn -f erp-order/pom.xml -pl erp-order-infrastructure compile` 通过
- [x] 3.4 `schema.sql`：删除 confirm_by/confirm_at，新增 pay_by/pay_at、ship_by/ship_at、sign_by/sign_at；开发环境 `DROP TABLE t_sales_order` 后重启重建 — 验证：`SHOW COLUMNS FROM t_sales_order` 含新列且无 confirm 列

## 4. 接口层：端点与请求

- [x] 4.1 删除 `POST /api/sales-orders/{id}/confirm` 端点与 `ConfirmSalesOrderRequest` — 验证：`mvn -f erp-order/pom.xml -pl erp-order-interfaces compile` 通过
- [x] 4.2 新增 `Pay/Ship/SignSalesOrderRequest`（operatorId 校验，参照 `SubmitSalesOrderRequest`）与 `POST /{id}/pay`、`POST /{id}/ship`、`POST /{id}/sign` 三个端点 — 验证：`mvn -f erp-order/pom.xml -pl erp-order-interfaces compile` 通过
- [x] 4.3 新增接口集成测试（starter，MySQL/Testcontainers）：状态流转矩阵——合法流转 200、非法流转 409、订单不存在 404 — 验证：`mvn -f erp-order/pom.xml test -Dtest='*SalesOrder*'` 通过
- [x] 4.4 `GlobalExceptionHandler` 新增 `InventoryOperationException` → 502（code 50201）映射 — 验证：`mvn -f erp-order/pom.xml -pl erp-order-interfaces compile` 通过

## 5. 文档与整体验证

- [x] 5.1 更新 `specs/001-sales-order/{spec,design,tasks}.md` 与 `CLAUDE.md`（状态机图、CQRS 用例映射、端点清单、状态取值）— 验证：grep 无 DRAFT/SUBMITTED/CONFIRMED 残留引用，文档与实际端点一致
- [x] 5.2 全量构建：`mvn -f erp-order/pom.xml clean verify`（含 ArchitectureTest 架构约束）— 验证：全部模块测试通过
- [x] 5.3 冒烟：启动服务走通 创建→提交→标记已支付（触发库存预留）→发货→签收，并验证取消分支与 409 场景 — 验证：各步骤 HTTP 返回预期状态码

## Workflow follow-up

- 实现完成并评审通过后运行 `/opsx:archive` 归档本变更，归档后 `openspec/specs/sales-order/spec.md` 主规格将建立。
