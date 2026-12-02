# 销售订单 任务拆解

> 每条任务都标注对应需求编号；技术方案见 [design.md](./design.md)。
> 2026-11-13 按履约驱动六状态模型重构（openspec change: optimize-order-state-machine），全部任务已完成。

## 1. 任务清单

| 编号 | 任务 | 对应需求 | 依赖 | 完成标准 | 状态 |
| --- | --- | --- | --- | --- | --- |
| T-1 | 领域模型重构：`SalesOrderStatus` 六状态枚举 + `SalesOrderEntity`（submit 语义调整、移除主管确认方法、新增 pay/ship/sign、cancel 守卫收紧、审计字段增减） | FR-1~FR-8 | 无 | 领域单测 22 个通过 | 已完成 |
| T-2 | 领域状态机测试：合法流转断言目标状态与审计字段；非法流转矩阵（跳级/回退/重复取消/终态操作）断言 409 | FR-1~FR-8 | T-1 | `erp-order-domain` test 通过（22 个测试） | 已完成 |
| T-3 | 移除主管确认能力：相关 Command/Handler/Transaction、端点与审计字段（BREAKING） | — | T-1 | 代码库无相关残留引用 | 已完成 |
| T-4 | 新增 `PaySalesOrderCommand/Handler/Transaction`：Inventory-first 编排（预检 → 事务外预留 → 事务内 reload + setReservationNo + pay），预留失败订单保持 PENDING_PAYMENT | FR-4 | T-1 | Handler 单测覆盖 AC-7/AC-8/AC-9 | 已完成 |
| T-5 | 新增 `ShipSalesOrderCommand/Handler`、`SignSalesOrderCommand/Handler`（单个 `@Transactional` Handler） | FR-5, FR-6 | T-1 | Handler 单测通过 | 已完成 |
| T-6 | `CancelSalesOrderHandler` 结构保持：事务内 cancel、事务外 release（失败仅记日志） | FR-7 | T-1 | Handler 单测覆盖 AC-14/AC-15 | 已完成 |
| T-7 | 持久化：`SalesOrderPO`/`schema.sql` 审计列替换为 pay/ship/sign、`reservation_no` 保留、reconstruct 对齐；开发环境删表重建 | FR-1~FR-8 | T-1 | `SHOW COLUMNS` 含新列且无旧审计列 | 已完成 |
| T-8 | 读模型：`SalesOrderView` 增加提交/支付/发货/签收/取消审计字段，映射补充 | FR-9 | T-7 | `erp-order-infrastructure` compile 通过 | 已完成 |
| T-9 | 接口层：端点增删（移除主管确认端点，+pay/ship/sign）、`Pay/Ship/SignSalesOrderRequest`、`GlobalExceptionHandler` 新增 `InventoryOperationException` → 502（code 50201） | FR-1~FR-8 | T-3~T-6 | `erp-order-interfaces` test 通过 | 已完成 |
| T-10 | 写侧 Handler Mockito 测试：pay 预留成功/失败/预检 409 且不调用库存、ship/sign/cancel 守卫与审计字段 | FR-1~FR-8 | T-4~T-6 | `erp-order-application` test 通过（13 个测试） | 已完成 |
| T-11 | 接口集成测试：状态流转矩阵（合法 200、非法 409、不存在 404，真实 MySQL + MockMvc + 库存端口 mock） | FR-1~FR-10 | T-9 | `-Dtest='*SalesOrder*'` 通过（6 个集成测试） | 已完成 |
| T-12 | 文档同步：`specs/001-sales-order/*`、`CLAUDE.md`（状态机图、CQRS 用例映射、端点清单、状态取值） | — | 全部 | 文档与当前六状态模型、实际端点一致 | 已完成 |

## 2. 里程碑

| 里程碑 | 包含任务 | 出口条件 |
| --- | --- | --- |
| M0 领域与状态机 | T-1, T-2 | 六状态状态机 + 领域测试全绿 |
| M1 写侧 | T-3~T-6, T-10 | 全部写用例 Handler 单测通过 |
| M2 可交付 | T-7~T-9, T-11, T-12 | 持久化/接口/集成测试/文档全部完成 |

## 3. 验证命令

```bash
# 全量构建（含架构约束测试）
mvn -f erp-order/pom.xml clean verify

# 销售订单全部测试（领域 + Handler + 接口集成）
mvn -f erp-order/pom.xml test -Dtest='*SalesOrder*'
```

## 4. 备注

- 单号前缀 `SO`，格式 `SO{yyyyMMdd}{6位序号}`，`OrderNoGenerator`（application）+ `OrderNoSequenceAdapter`（infrastructure）生成
- 库存预留时机：标记已支付（Inventory-first：事务外预留、事务内落状态；AGENTS §6.3/§6.4）
- schema.sql 需要 `spring.sql.init.mode=always`，MyBatis-Plus `mybatis-plus.configuration.map-underscore-to-camel-case=true`
- `CREATE TABLE IF NOT EXISTS` 不修改已存在表：开发环境结构变更需 `DROP TABLE t_sales_order` 后重启重建（无存量数据，无迁移脚本）
- 所有 Mapper 统一由启动类 `@MapperScan("com.example.erp.infrastructure.order.persistence.mapper")` 扫描，接口上不加 `@Mapper`
