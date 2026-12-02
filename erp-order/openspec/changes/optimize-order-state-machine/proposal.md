# Proposal

## Why

现有状态机（DRAFT → SUBMITTED → CONFIRMED）是审批驱动模型，与实际销售履约过程（支付 → 发货 → 签收）不匹配：订单无法表达「待支付」「已发货」等业务进度，主管确认后即失去状态追踪能力。需要将其重构为履约驱动的六状态模型：创建、待支付、已支付、已发货、已签收、已取消，每个状态只允许特定的流转，使订单全生命周期可追溯。

## What Changes

- 状态枚举由 `DRAFT/SUBMITTED/CONFIRMED/CANCELLED` 重构为 `CREATED/PENDING_PAYMENT/PAID/SHIPPED/SIGNED/CANCELLED`（对应业务状态：创建/待支付/已支付/已发货/已签收/已取消）
- **BREAKING**：删除「主管确认」能力——移除 `POST /api/sales-orders/{id}/confirm` 端点、`ConfirmSalesOrderCommand/Handler/Transaction`，以及 `confirm_by/confirm_at` 审计字段
- 「提交」语义变更：原 DRAFT→SUBMITTED（提交审批）改为 CREATED→PENDING_PAYMENT（提交订单、进入待支付）
- 新增三个人工触发的状态流转端点与命令：`POST /{id}/pay`（标记已支付）、`POST /{id}/ship`（发货）、`POST /{id}/sign`（签收），均记录操作人与时间（新增 `pay_by/pay_at`、`ship_by/ship_at`、`sign_by/sign_at`）
- 取消规则收紧：仅创建/待支付/已支付可取消；已发货、已签收不可取消；已支付订单取消时退款在线下处理，系统仅记录取消
- 库存预留时机从「确认」移至「标记已支付」（保留 Inventory-first 编排模式：事务外预留、事务内落状态，超时自动释放兜底）；预留前先做状态预检（非待支付状态直接 409，不调用库存服务）
- 修改/删除规则不变：仅创建状态允许修改与删除
- 分页查询的状态筛选参数取值更新为六个新状态；详情返回新增支付/发货/签收审计字段
- `schema.sql` 与项目文档（`specs/001-sales-order/*`、`CLAUDE.md`）同步更新
- 无存量数据（已确认），不提供旧状态迁移脚本，直接更新建表脚本与枚举

## Capabilities

### New Capabilities

- `sales-order`: 销售订单生命周期能力——创建、修改、提交、标记支付、发货、签收、取消、删除与查询，以及严格的状态机流转规则（每状态仅允许特定流转）。首次将销售订单能力纳入 OpenSpec 规格管理。

### Modified Capabilities

（无——`openspec/specs/` 下当前没有既有能力规格）

## Impact

- **领域层**：`SalesOrderStatus` 枚举（6 个新值）；`SalesOrderEntity`（`submit` 语义调整、删除 `confirm`、新增 `pay/ship/sign`、`cancel` 守卫调整、审计字段增减）
- **应用层**：删除 `ConfirmSalesOrderCommand/Handler/Transaction`；新增 `PaySalesOrderCommand/Handler/Transaction`、`ShipSalesOrderCommand/Handler`、`SignSalesOrderCommand/Handler`；库存预留编排从 confirm 移至 pay；cancel 释放逻辑不变（有预留单号才释放）
- **基础设施**：`SalesOrderPO`、`SalesOrderPersistenceConverter`（MapStruct 自动跟随）、`schema.sql`（审计列替换与新增）
- **接口层**：`SalesOrderController` 端点增删；新增 `Pay/Ship/SignSalesOrderRequest`；`GlobalExceptionHandler` 的 409 映射不变，新增 `InventoryOperationException` → 502（code 50201）映射
- **测试**：领域状态机测试、写侧 Handler 测试、集成测试、`ArchitectureTest` 扫描断言更新
- **下游系统**：erp-inventory 库存预留触发点随 confirm 移除、随 pay 新增；取消释放调用不变
- **文档**：`specs/001-sales-order/{spec,design,tasks}.md`、`CLAUDE.md` 的状态机与用例映射
