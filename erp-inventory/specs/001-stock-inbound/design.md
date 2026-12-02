# 采购入库 技术设计

- 状态：已批准（示例）
- 对应规格：[spec.md](./spec.md)
- 负责人：库存组
- 创建日期：2026-11-10
- 最后更新：2026-11-10

> 本文件只描述**怎么实现**：领域模型、CQRS 用例、表结构、接口契约与并发策略。
> 需求与验收标准以 `spec.md` 为准，两者冲突时先改规格再改设计。

## 1. 设计目标与约束

- 遵循 AGENTS.md：洋葱架构 + CQRS，`interfaces → application → domain ← infrastructure`
- 写侧一个用例一个 `Command` + `Handler`；读侧一个查询一个 `Query` + `QueryHandler` + `View`
- 金额与数量统一 `BigDecimal`；乐观锁防并发，逻辑删除
- 本期不做事件驱动；确认入库在同一个本地事务内完成

## 2. 分层映射

| 层 | 本特性涉及的元素 |
| --- | --- |
| interfaces | `StockInboundController`、5 组 Request / Response |
| application.command | `CreateStockInboundHandler`、`ConfirmStockInboundHandler`、`CancelStockInboundHandler` |
| application.query | `GetStockInboundQueryHandler`、`PageStockInboundQueryHandler` |
| domain | `StockInboundEntity`、`StockInboundItem`、`StockBalanceEntity`、两个 Repository 接口、领域异常 |
| infrastructure | `StockInboundPO`、`StockInboundItemPO`、`StockBalancePO`、Mapper、Converter、RepositoryImpl、QueryRepositoryImpl |

## 3. 领域模型

### 3.1 StockInboundEntity（聚合根）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | Long | 主键 |
| orderNo | String | 业务单号，创建时生成 |
| supplierId / supplierName | Long / String | 供应商（快照） |
| warehouseId | Long | 仓库 |
| status | enum | `DRAFT` / `CONFIRMED` / `CANCELLED` |
| items | List<StockInboundItem> | 明细，不可变返回 |
| totalAmount | BigDecimal | 明细金额汇总，创建时计算 |
| confirmedBy / confirmedAt | Long / LocalDateTime | 确认审计 |
| cancelledBy / cancelledAt | Long / LocalDateTime | 取消审计 |

行为与不变量：

- `create(orderNo, supplier, warehouseId, items, operator)`：明细非空、每行数量 > 0、单价 ≥ 0，初始 `DRAFT`
- `confirm(operator)`：仅 `DRAFT` 可确认；置 `CONFIRMED` 并记录审计；否则抛 `StockInboundStatusException`
- `cancel(operator)`：仅 `DRAFT` 可取消；置 `CANCELLED`
- 不暴露 setter；`items` 通过 `Collections.unmodifiableList` 返回
- `reconstruct(...)` 仅供 `StockInboundRepositoryImpl` 重建使用

### 3.2 StockInboundItem（值对象）

`productId`、`productName`（快照）、`quantity`（`BigDecimal`，4 位小数）、`unitPrice`（`BigDecimal`，2 位小数），`amount = quantity × unitPrice`（2 位小数，`RoundingMode.HALF_UP`）。

### 3.3 StockBalanceEntity（独立聚合）

`warehouseId` + `productId` 唯一决定一条余额记录。

- `createIfAbsent(warehouseId, productId)`：余额为 0
- `increase(BigDecimal delta)`：校验 delta > 0，累加数量
- 并发通过 `@Version` 乐观锁控制

> 聚合边界：`StockInbound` 与 `StockBalance` 是两个聚合，由 `ConfirmStockInboundHandler` 在同一事务内编排，不在聚合间直接持有引用。

### 3.4 状态机

```
DRAFT ──confirm()──▶ CONFIRMED
  │
  └──cancel()──▶ CANCELLED
```

`CONFIRMED` / `CANCELLED` 为终态，不可再流转。

## 4. CQRS 用例设计

### 4.1 写侧

| 用例 | Command | Handler | 事务内动作 |
| --- | --- | --- | --- |
| 创建草稿 | `CreateStockInboundCommand` | `CreateStockInboundHandler` | 构造聚合并保存 |
| 确认入库 | `ConfirmStockInboundCommand` | `ConfirmStockInboundHandler` | 加载聚合 → `confirm()` → 按明细累加余额 → 保存 |
| 取消草稿 | `CancelStockInboundCommand` | `CancelStockInboundHandler` | 加载聚合 → `cancel()` → 保存 |

- 三个 Handler 均标注 `@Transactional`，返回 `CreateStockInboundResult`（id + orderNo）或 `void`
- Handler 内不写业务判断，状态与数量校验全部在聚合方法中
- 确认时若同一商品出现多行明细，先按 `productId` 合并数量再累加，避免同键多次更新

### 4.2 读侧

| 查询 | Query | 返回 View |
| --- | --- | --- |
| 详情 | `GetStockInboundQuery(id)` | `StockInboundView`（含明细） |
| 分页列表 | `PageStockInboundQuery(warehouseId, status, from, to, page, size)` | `Page<StockInboundListItemView>` |

- `StockInboundQueryRepositoryImpl` 使用 MyBatis-Plus 分页与联表，按 `created_at DESC, id DESC` 排序
- 详情查询：主表 + 明细一次查出后在内存组装，避免 N+1

## 5. 并发与幂等

| 问题 | 方案 |
| --- | --- |
| 同一单据并发确认 | 聚合状态校验 + `t_stock_inbound.version` 乐观锁；更新影响行数为 0 时抛并发冲突 |
| 同一商品并发入库 | `t_stock_balance.version` 乐观锁；冲突时整体事务回滚 |
| 重复确认 | 语义幂等：已确认单据直接拒绝（409），库存不会重复累加 |

说明：`spec.md` FR-3 的「幂等」指**结果幂等**（不重复累加），不要求重复请求返回 200；接口约定重复确认返回 409。

## 6. 数据库设计

```sql
CREATE TABLE t_stock_inbound (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    order_no      VARCHAR(32)   NOT NULL,
    supplier_id   BIGINT        NOT NULL,
    supplier_name VARCHAR(128)  NOT NULL,
    warehouse_id  BIGINT        NOT NULL,
    status        VARCHAR(20)   NOT NULL,
    total_amount  DECIMAL(18,2) NOT NULL,
    confirmed_by  BIGINT        NULL,
    confirmed_at  DATETIME      NULL,
    cancelled_by  BIGINT        NULL,
    cancelled_at  DATETIME      NULL,
    version       INT           NOT NULL DEFAULT 0,
    deleted       TINYINT       NOT NULL DEFAULT 0,
    created_at    DATETIME      NOT NULL,
    updated_at    DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_warehouse_status_created (warehouse_id, status, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE t_stock_inbound_item (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    inbound_id    BIGINT        NOT NULL,
    product_id    BIGINT        NOT NULL,
    product_name  VARCHAR(128)  NOT NULL,
    quantity      DECIMAL(18,4) NOT NULL,
    unit_price    DECIMAL(18,2) NOT NULL,
    amount        DECIMAL(18,2) NOT NULL,
    deleted       TINYINT       NOT NULL DEFAULT 0,
    created_at    DATETIME      NOT NULL,
    updated_at    DATETIME      NOT NULL,
    PRIMARY KEY (id),
    KEY idx_inbound_id (inbound_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE t_stock_balance (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    warehouse_id BIGINT        NOT NULL,
    product_id   BIGINT        NOT NULL,
    quantity     DECIMAL(18,4) NOT NULL DEFAULT 0,
    version      INT           NOT NULL DEFAULT 0,
    deleted      TINYINT       NOT NULL DEFAULT 0,
    created_at   DATETIME      NOT NULL,
    updated_at   DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_warehouse_product (warehouse_id, product_id, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
```

- 表结构与 `spec.md` 第 7 节一致，DDL 落在 `src/main/resources/schema.sql`
- 明细无乐观锁：只随聚合根整体写入（先按 `inbound_id` 删除再插入）
- 逻辑删除对唯一键的影响：`uk_warehouse_product` 包含 `deleted`，避免删除后无法重建

## 7. 接口契约

统一响应体 `ApiResponse<T>`：`{ "code": 0, "message": "ok", "data": ... }`。

### 7.1 创建入库单 `POST /api/stock-inbounds` → 201

```json
{
  "supplierId": 1001,
  "supplierName": "示例供应商",
  "warehouseId": 1,
  "items": [
    { "productId": 2001, "productName": "螺丝", "quantity": 5, "unitPrice": 2.50 }
  ]
}
```

响应 `data`：`{ "id": 1, "orderNo": "SI20261110000001" }`

### 7.2 确认入库 `POST /api/stock-inbounds/{id}/confirm` → 200

请求体：`{ "operatorId": 9001 }`；响应 `data` 为 `null`。
已确认/已取消 → 409 `{"code": 40901, "message": "单据状态不允许确认"}`。

### 7.3 取消入库 `POST /api/stock-inbounds/{id}/cancel` → 200

请求体：`{ "operatorId": 9001 }`；非草稿 → 409。

### 7.4 详情 `GET /api/stock-inbounds/{id}` → 200

```json
{
  "id": 1,
  "orderNo": "SI20261110000001",
  "supplierName": "示例供应商",
  "warehouseId": 1,
  "status": "DRAFT",
  "totalAmount": 12.50,
  "items": [
    { "productId": 2001, "productName": "螺丝", "quantity": 5, "unitPrice": 2.50, "amount": 12.50 }
  ],
  "createdAt": "2026-11-10T10:00:00",
  "updatedAt": "2026-11-10T10:00:00"
}
```

### 7.5 分页列表 `GET /api/stock-inbounds?warehouseId=1&status=DRAFT&from=...&to=...&page=1&size=10` → 200

`data`：`{ "records": [...], "total": 30, "page": 1, "size": 10 }`，按创建时间倒序。

## 8. 异常与错误码

| 场景 | 异常 | HTTP | code |
| --- | --- | --- | --- |
| 明细为空 / 数量非法 | `InvalidStockInboundException` | 400 | 40001 |
| 状态不允许流转 | `StockInboundStatusException` | 409 | 40901 |
| 乐观锁冲突 | `ConcurrentModificationException`（领域异常包装） | 409 | 40902 |
| 单据不存在 | `StockInboundNotFoundException` | 404 | 40401 |

统一由 `GlobalExceptionHandler` 转换，Controller 内不写 `try-catch`。

## 9. 测试策略

| 层级 | 覆盖内容 | 对应验收 |
| --- | --- | --- |
| 领域单测 | 创建不变量、confirm/cancel 状态流转、金额计算 | AC-2、AC-4、AC-7 |
| Handler 单测 | 成功路径、重复确认、乐观锁冲突（Mockito mock Repository） | AC-3、AC-4、AC-5 |
| 集成测试 | 确认后余额变化、分页与排序 | AC-1、AC-3、AC-8 |

## 10. 追溯矩阵

| 需求 | 设计元素 | 任务 | 验收 |
| --- | --- | --- | --- |
| FR-1 | `StockInboundEntity.create`、`CreateStockInboundHandler` | T-1、T-3、T-10 | AC-1、AC-2 |
| FR-2 | `ConfirmStockInboundHandler`、`StockBalanceEntity.increase` | T-2、T-4 | AC-3 |
| FR-3 | 状态校验 + 乐观锁（第 5 节） | T-4 | AC-4、AC-5 |
| FR-4 | `StockInboundEntity.cancel`、`CancelStockInboundHandler` | T-5 | AC-6、AC-7 |
| FR-5 | `GetStockInboundQueryHandler` | T-7 | AC-1 回读 |
| FR-6 | `PageStockInboundQueryHandler` | T-8 | AC-8 |

## 11. 备选方案与取舍

| 方案 | 结论 | 原因 |
| --- | --- | --- |
| 用库存流水表作为唯一事实来源，余额为派生值 | 本期不采用 | 需要事件/重算机制，超出当前范围；先做余额直改 + 审计字段 |
| 用幂等键（请求 ID）实现重复确认 | 本期不采用 | 状态机已能保证结果幂等，避免额外表 |
| 确认时锁定余额行（`SELECT ... FOR UPDATE`） | 不采用 | 乐观锁 + 事务重试成本更低，冲突概率低 |

## 12. 风险

| 编号 | 风险 | 应对 |
| --- | --- | --- |
| D-R1 | 高并发下余额乐观锁冲突率上升 | 冲突返回 409 由调用方重试；后续可评估重试或悲观锁 |
| D-R2 | 逻辑删除与唯一键组合 | 唯一键包含 `deleted`，删除后允许重建余额记录 |
| D-R3 | 商品名称快照与主数据不一致 | 本期接受，展示以快照为准 |
