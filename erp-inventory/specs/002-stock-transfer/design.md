# 库存调拨 技术设计

- 状态：评审中
- 对应规格：[spec.md](./spec.md)
- 依赖设计：[001-stock-inbound/design.md](../001-stock-inbound/design.md)（库存余额模型）
- 负责人：库存组
- 创建日期：2026-11-10
- 最后更新：2026-11-10

> 只描述「怎么实现」，需求与验收标准以 `spec.md` 为准。

## 1. 设计目标与约束

- 遵循 AGENTS.md：洋葱架构 + CQRS，`interfaces → application → domain ← infrastructure`
- 确认调拨必须在**同一个本地事务**内完成源仓扣减与目标仓增加，任一失败整体回滚
- 数量统一 `BigDecimal`（4 位小数）；乐观锁防并发；逻辑删除
- 不引入审批、事件、在途库存，保持单事务直改余额

## 2. 分层映射

| 层 | 本特性涉及的元素 |
| --- | --- |
| interfaces | `StockTransferController`、5 组 Request / Response |
| application.command | `CreateStockTransferHandler`、`ConfirmStockTransferHandler`、`CancelStockTransferHandler` |
| application.query | `GetStockTransferQueryHandler`、`PageStockTransferQueryHandler` |
| domain | `StockTransferEntity`、`StockTransferItem`、复用 `StockBalanceEntity`、2 个 Repository 接口、领域异常 |
| infrastructure | `StockTransferPO`、`StockTransferItemPO`、复用 `StockBalancePO`、Mapper、Converter、RepositoryImpl、QueryRepositoryImpl |

## 3. 领域模型

### 3.1 StockTransferEntity（聚合根）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | Long | 主键 |
| transferNo | String | 业务单号，创建时生成 |
| sourceWarehouseId | Long | 源仓 |
| targetWarehouseId | Long | 目标仓 |
| status | enum | `DRAFT` / `CONFIRMED` / `CANCELLED` |
| items | List<StockTransferItem> | 明细，不可变返回 |
| totalQuantity | BigDecimal | 明细数量汇总 |
| confirmedBy / confirmedAt | Long / LocalDateTime | 确认审计 |
| cancelledBy / cancelledAt | Long / LocalDateTime | 取消审计 |

行为与不变量：

- `create(transferNo, sourceWarehouseId, targetWarehouseId, items, operator)`
  - 源仓 ≠ 目标仓，否则抛 `InvalidStockTransferException`
  - 明细非空，每行数量 > 0
  - 初始状态 `DRAFT`，`totalQuantity` 由明细汇总
- `confirm(operator)`
  - 仅 `DRAFT` 可确认，否则抛 `StockTransferStatusException`
  - 置 `CONFIRMED` 并记录审计；**不在此方法内改余额**（余额是另一个聚合）
- `cancel(operator)`
  - 仅 `DRAFT` 可取消；置 `CANCELLED`
- 不暴露 setter；`items` 返回 `Collections.unmodifiableList`
- `reconstruct(...)` 仅供 `StockTransferRepositoryImpl` 使用

### 3.2 StockTransferItem（值对象）

`productId`、`productName`（快照）、`quantity`（`BigDecimal`，4 位小数，> 0）。

### 3.3 复用 StockBalanceEntity

来自 001 的余额聚合，按 `warehouseId + productId` 唯一。本特性新增行为：

- `decrease(BigDecimal delta)`：delta > 0 且 `quantity - delta >= 0`，否则抛 `InsufficientStockException`
- `increase(BigDecimal delta)`：沿用 001 实现
- 目标仓记录不存在时，先 `createIfAbsent(...)` 再 `increase`

### 3.4 状态机

```
DRAFT ──confirm()──▶ CONFIRMED
  │
  └──cancel()──▶ CANCELLED
```

终态不可再流转。

## 4. CQRS 用例设计

### 4.1 写侧

| 用例 | Command | Handler | 事务内动作 |
| --- | --- | --- | --- |
| 创建草稿 | `CreateStockTransferCommand` | `CreateStockTransferHandler` | 构造聚合并保存 |
| 确认调拨 | `ConfirmStockTransferCommand` | `ConfirmStockTransferHandler` | 加载聚合 → `confirm()` → 扣源仓/加目标仓 → 保存 |
| 取消草稿 | `CancelStockTransferCommand` | `CancelStockTransferHandler` | 加载聚合 → `cancel()` → 保存 |

`ConfirmStockTransferHandler` 的关键流程：

1. `findById` 加载聚合，不存在抛 `StockTransferNotFoundException`
2. 调用 `transfer.confirm(operatorId)`，状态非法直接失败
3. 明细按 `productId` 合并数量
4. 组装涉及的余额键：`(source, product)` 与 `(target, product)`，**统一排序**后依次加载，避免并发更新顺序不一致
5. 源仓余额不存在视为 0 → `decrease` 抛 `InsufficientStockException`
6. 目标仓余额不存在则初始化后 `increase`
7. 保存余额（乐观锁，影响行数为 0 抛并发冲突）
8. 保存调拨单（`@Version` 校验）

- 整个方法标注 `@Transactional(rollbackFor = Exception.class)`
- Handler 只编排，状态与数量规则在聚合内

### 4.2 读侧

| 查询 | Query | 返回 View |
| --- | --- | --- |
| 详情 | `GetStockTransferQuery(id)` | `StockTransferView`（含明细） |
| 分页列表 | `PageStockTransferQuery(sourceWarehouseId, targetWarehouseId, status, from, to, page, size)` | `Page<StockTransferListItemView>` |

- 列表使用 MyBatis-Plus `Page`，按 `created_at DESC, id DESC` 排序
- 详情主表 + 明细两次查询后内存组装，避免 N+1

## 5. 并发与幂等

| 问题 | 方案 |
| --- | --- |
| 同一调拨单并发确认 | 聚合状态校验 + `t_stock_transfer.version` 乐观锁 |
| 同一商品跨仓并发调拨 | 相关余额行按固定顺序更新，`t_stock_balance.version` 乐观锁；冲突整体回滚 |
| 重复确认 | 结果幂等：已确认直接拒绝（409），余额不重复变化 |
| 负库存 | `StockBalanceEntity.decrease` 内校验，不依赖数据库 |

说明：固定顺序指按 `(warehouseId, productId)` 升序处理，降低两个调拨单交叉更新时死锁/冲突概率。

## 6. 数据库设计

```sql
CREATE TABLE t_stock_transfer (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    transfer_no         VARCHAR(32)   NOT NULL,
    source_warehouse_id BIGINT        NOT NULL,
    target_warehouse_id BIGINT        NOT NULL,
    status              VARCHAR(20)   NOT NULL,
    total_quantity      DECIMAL(18,4) NOT NULL,
    confirmed_by        BIGINT        NULL,
    confirmed_at        DATETIME      NULL,
    cancelled_by        BIGINT        NULL,
    cancelled_at        DATETIME      NULL,
    version             INT           NOT NULL DEFAULT 0,
    deleted             TINYINT       NOT NULL DEFAULT 0,
    created_at          DATETIME      NOT NULL,
    updated_at          DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_transfer_no (transfer_no),
    KEY idx_source_status_created (source_warehouse_id, status, created_at),
    KEY idx_target_created (target_warehouse_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE t_stock_transfer_item (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    transfer_id  BIGINT        NOT NULL,
    product_id   BIGINT        NOT NULL,
    product_name VARCHAR(128)  NOT NULL,
    quantity     DECIMAL(18,4) NOT NULL,
    deleted      TINYINT       NOT NULL DEFAULT 0,
    created_at   DATETIME      NOT NULL,
    updated_at   DATETIME      NOT NULL,
    PRIMARY KEY (id),
    KEY idx_transfer_id (transfer_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
```

- 复用 001 的 `t_stock_balance`，不新增余额表
- 明细随聚合整体写入：先按 `transfer_id` 删除再插入
- 调拨单本身不存金额，`total_quantity` 仅用于列表展示

## 7. 接口契约

统一响应体 `ApiResponse<T>`：`{ "code": 0, "message": "ok", "data": ... }`。

### 7.1 创建调拨单 `POST /api/stock-transfers` → 201

```json
{
  "sourceWarehouseId": 1,
  "targetWarehouseId": 2,
  "items": [
    { "productId": 2001, "productName": "螺丝", "quantity": 3 }
  ]
}
```

响应 `data`：`{ "id": 1, "transferNo": "ST20261110000001" }`

### 7.2 确认 `POST /api/stock-transfers/{id}/confirm` → 200

请求体：`{ "operatorId": 9001 }`；响应 `data` 为 `null`。

- 库存不足 → 409 `{"code": 40903, "message": "源仓库存不足"}`
- 状态非法 → 409 `{"code": 40901, "message": "单据状态不允许确认"}`

### 7.3 取消 `POST /api/stock-transfers/{id}/cancel` → 200

请求体：`{ "operatorId": 9001 }`；非草稿 → 409。

### 7.4 详情 `GET /api/stock-transfers/{id}` → 200

```json
{
  "id": 1,
  "transferNo": "ST20261110000001",
  "sourceWarehouseId": 1,
  "targetWarehouseId": 2,
  "status": "CONFIRMED",
  "totalQuantity": 3,
  "items": [
    { "productId": 2001, "productName": "螺丝", "quantity": 3 }
  ],
  "confirmedBy": 9001,
  "confirmedAt": "2026-11-10T10:05:00",
  "createdAt": "2026-11-10T10:00:00",
  "updatedAt": "2026-11-10T10:05:00"
}
```

### 7.5 分页列表 `GET /api/stock-transfers?sourceWarehouseId=1&status=DRAFT&page=1&size=10` → 200

`data`：`{ "records": [...], "total": 25, "page": 1, "size": 10 }`，按创建时间倒序。

## 8. 错误码

| 场景 | 异常 | HTTP | code |
| --- | --- | --- | --- |
| 明细为空 / 数量非法 / 源仓与目标仓相同 | `InvalidStockTransferException` | 400 | 40002 |
| 状态不允许流转 | `StockTransferStatusException` | 409 | 40901 |
| 乐观锁冲突 | `ConcurrentModificationException`（领域异常包装） | 409 | 40902 |
| 源仓库存不足 | `InsufficientStockException` | 409 | 40903 |
| 调拨单不存在 | `StockTransferNotFoundException` | 404 | 40401 |

统一由 `GlobalExceptionHandler` 转换。

## 9. 测试策略

| 层级 | 覆盖内容 | 对应验收 |
| --- | --- | --- |
| 领域单测 | 创建不变量（源目标相同、空明细、非法数量）、confirm/cancel 流转 | AC-2、AC-3、AC-6、AC-8 |
| 领域单测 | `StockBalanceEntity.decrease` 余额不足、边界值 0 | AC-5 |
| Handler 单测 | 确认成功、库存不足、重复确认、乐观锁冲突（Mockito） | AC-4、AC-5、AC-6、AC-7 |
| 集成测试 | 确认后两仓余额变化、回滚、分页排序 | AC-4、AC-7、AC-10 |

## 10. 追溯矩阵

| 需求 | 设计元素 | 任务 | 验收 |
| --- | --- | --- | --- |
| FR-1 | `StockTransferEntity.create`、`CreateStockTransferHandler` | T-1、T-3、T-10 | AC-1、AC-2 |
| FR-2 | `ConfirmStockTransferHandler`、`StockBalanceEntity.increase/decrease` | T-2、T-4 | AC-4 |
| FR-3 | `decrease` 余额校验 + 事务回滚 | T-2、T-4 | AC-5 |
| FR-4 | `create` 源目标仓校验 | T-1 | AC-3 |
| FR-5 | 状态校验 + 乐观锁（第 5 节） | T-4 | AC-6、AC-7 |
| FR-6 | `StockTransferEntity.cancel`、`CancelStockTransferHandler` | T-5 | AC-8 |
| FR-7 | `GetStockTransferQueryHandler` | T-7 | AC-9 |
| FR-8 | `PageStockTransferQueryHandler` | T-8 | AC-10 |

## 11. 备选方案与取舍

| 方案 | 结论 | 原因 |
| --- | --- | --- |
| 拆成「源仓出库单 + 目标仓入库单」两步 | 不采用 | 中间态可能导致一边已扣一边未加，需要补偿机制 |
| 在途库存（先出库、后入库） | 不采用 | 本期无运输环节，单事务直改余额更简单可靠 |
| 悲观锁 `SELECT ... FOR UPDATE` | 不采用 | 乐观锁 + 固定顺序冲突成本更低 |

## 12. 风险

| 编号 | 风险 | 应对 |
| --- | --- | --- |
| D-R1 | 001 的余额模型变更导致本设计失效 | 以 `StockBalanceEntity` 契约为准，变更时同步修订第 3.3 节 |
| D-R2 | 多明细跨多商品时乐观锁冲突率升高 | 统一更新顺序，冲突返回 409 由调用方重试 |
| D-R3 | 调拨单与余额跨聚合，事务边界过长 | 仅两次余额读改写 + 一次单据保存，控制在单事务内 |
