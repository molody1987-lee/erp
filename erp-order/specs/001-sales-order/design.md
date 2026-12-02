# 销售订单 技术设计

- 状态：已实现
- 对应规格：[spec.md](./spec.md)
- 负责人：订单组
- 创建日期：2026-11-10
- 最后更新：2026-11-13

## 1. 设计目标与约束

- 遵循 AGENTS.md：洋葱架构 + CQRS，`interfaces → application → domain ← infrastructure`
- 写侧一个用例一个 `Command` + `Handler`；读侧一个查询一个 `Query` + `QueryHandler` + `View`
- 金额与数量统一 `BigDecimal`；乐观锁防并发，逻辑删除
- 库存预留采用 Inventory-first 编排：远程调用不进本地事务（AGENTS §6.3），本地写库由独立 Transaction Bean 承担（AGENTS §6.4）
- 状态流转守卫全部收敛在聚合根，单一守卫点
- 本期不做事件驱动、不做出库联动、不做客户主数据校验
- 代码风格对齐 erp-inventory/erp-purchase 既有实现

## 2. 分层映射

| 层 | 本特性涉及的元素 |
| --- | --- |
| interfaces | `SalesOrderController`、10 组 Request / Response、`GlobalExceptionHandler` |
| application.command | `CreateSalesOrderHandler`、`ModifySalesOrderHandler`、`SubmitSalesOrderHandler`、`PaySalesOrderHandler` + `PaySalesOrderTransaction`、`ShipSalesOrderHandler`、`SignSalesOrderHandler`、`CancelSalesOrderHandler` + `CancelSalesOrderTransaction`、`DeleteSalesOrderHandler` |
| application.port | `InventoryPort`（预留/释放端口） |
| application.query | `GetSalesOrderQueryHandler`、`PageSalesOrderQueryHandler` |
| application | `OrderNoGenerator`、`InventoryOperationException` |
| domain | `SalesOrderEntity`、`SalesOrderItem`、`SalesOrderStatus`、`SalesOrderRepository` 接口、领域异常 |
| infrastructure | `SalesOrderPO`、`SalesOrderItemPO`、Mapper、Converter、RepositoryImpl、QueryRepositoryImpl、`OrderNoSequenceAdapter`、`InventoryFeignAdapter` |

## 3. 领域模型

### 3.1 SalesOrderEntity（聚合根）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | Long | 主键 |
| orderNo | String | 业务单号，创建时生成（前缀 SO） |
| customerId / customerName | Long / String | 客户（快照，本期 customerId 可空） |
| warehouseId | Long | 收货仓库 |
| reservationNo | String | 库存预留单号，标记已支付时写入 |
| status | enum | `CREATED` / `PENDING_PAYMENT` / `PAID` / `SHIPPED` / `SIGNED` / `CANCELLED` |
| items | List<SalesOrderItem> | 明细，不可变返回 |
| totalAmount | BigDecimal | 明细金额汇总，创建/修改时计算 |
| submitBy / submitAt | Long / LocalDateTime | 提交审计 |
| payBy / payAt | Long / LocalDateTime | 支付审计 |
| shipBy / shipAt | Long / LocalDateTime | 发货审计 |
| signBy / signAt | Long / LocalDateTime | 签收审计 |
| cancelBy / cancelAt | Long / LocalDateTime | 取消审计 |

行为与不变量：

- `create(orderNo, customerId, customerName, warehouseId, items)`：明细非空、每行数量 > 0、单价 ≥ 0，初始 `CREATED`
- `modify(customerId, customerName, warehouseId, items)`：仅 `CREATED` 可修改；重新校验明细
- `submit(operator)`：仅 `CREATED` 可提交；置 `PENDING_PAYMENT` 并记录审计
- `pay(operator)`：仅 `PENDING_PAYMENT` 可标记已支付；置 `PAID` 并记录审计
- `ship(operator)`：仅 `PAID` 可发货；置 `SHIPPED` 并记录审计
- `sign(operator)`：仅 `SHIPPED` 可签收；置 `SIGNED` 并记录审计
- `cancel(operator)`：`CREATED` / `PENDING_PAYMENT` / `PAID` 可取消；`SHIPPED` / `SIGNED` 拒绝、重复取消拒绝；置 `CANCELLED`
- `delete()`：仅 `CREATED` 可删除；不改变领域状态，由仓储层执行逻辑删除
- `setReservationNo(String)`：仓储/编排写入预留单号（仅此 setter 对外）
- 不暴露其他 setter；`items` 通过 `Collections.unmodifiableList` 返回
- `reconstruct(...)` 仅供 `SalesOrderRepositoryImpl` 重建使用

### 3.2 SalesOrderItem（值对象）

`productId`、`productName`（快照）、`quantity`（`BigDecimal`，4 位小数）、`unitPrice`（`BigDecimal`，2 位小数），`amount = quantity × unitPrice`（2 位小数，`RoundingMode.HALF_UP`）。

### 3.3 状态机

```
CREATED ──submit()──▶ PENDING_PAYMENT ──pay()──▶ PAID ──ship()──▶ SHIPPED ──sign()──▶ SIGNED
   │                       │                     │
   └────────cancel()───────┴─────────────────────┘──▶ CANCELLED
```

`SIGNED` / `CANCELLED` 为终态，不可再流转。

### 3.4 领域异常

| 异常类 | 触发场景 |
| --- | --- |
| `InvalidSalesOrderException` | 创建/修改时明细为空、数量非法、单价为负 |
| `SalesOrderStatusException` | 状态不允许的操作（修改非创建、重复提交、非待支付支付、未支付发货、未发货签收、取消已发货等） |
| `SalesOrderNotFoundException` | 查询/操作不存在的订单 |
| `InventoryOperationException`（application） | 调用库存服务失败（库存不足、服务不可用等），映射 502 |

## 4. CQRS 用例设计

### 4.1 写侧

| 用例 | Command | Handler | 事务内动作 |
| --- | --- | --- | --- |
| 创建 | `CreateSalesOrderCommand` | `CreateSalesOrderHandler` | 构造聚合并保存 |
| 修改 | `ModifySalesOrderCommand` | `ModifySalesOrderHandler` | 加载聚合 → `modify()` → 保存 |
| 提交进入待支付 | `SubmitSalesOrderCommand` | `SubmitSalesOrderHandler` | 加载聚合 → `submit()` → 保存 |
| 标记已支付 | `PaySalesOrderCommand` | `PaySalesOrderHandler` + `PaySalesOrderTransaction` | 预检状态 → 事务外 `InventoryPort.reserve` → 事务内 reload、`setReservationNo`、`pay()`、保存 |
| 发货 | `ShipSalesOrderCommand` | `ShipSalesOrderHandler` | 加载聚合 → `ship()` → 保存 |
| 签收 | `SignSalesOrderCommand` | `SignSalesOrderHandler` | 加载聚合 → `sign()` → 保存 |
| 取消 | `CancelSalesOrderCommand` | `CancelSalesOrderHandler` + `CancelSalesOrderTransaction` | 事务内 `cancel()`、返回预留单号 → 事务外 `InventoryPort.release` |
| 删除 | `DeleteSalesOrderCommand` | `DeleteSalesOrderHandler` | 加载聚合 → `delete()`（校验）→ 仓储层逻辑删除 |

- `PaySalesOrderHandler` 在调用库存端口**前**做状态预检：非 `PENDING_PAYMENT` 直接抛 `SalesOrderStatusException`（409），不产生库存调用；事务内聚合守卫保留，与乐观锁共同兜底并发
- 预留成功但本地事务失败：订单保持 `PENDING_PAYMENT` 可重试，reservation 由库存侧 `expire_at` 超时自动释放，无需补偿
- 取消释放失败仅记日志，不阻断取消（库存侧超时兜底）；仅存在预留单号时才释放
- Handler 内不写业务判断，状态与数量校验全部在聚合方法中（pay 预检为编排层对库存调用的保护，事务内守卫仍是权威守卫）
- 创建返回 `CreateSalesOrderResult`（id + orderNo），其余返回 `void`

### 4.2 读侧

| 查询 | Query | 返回 View |
| --- | --- | --- |
| 详情 | `GetSalesOrderQuery(id)` | `SalesOrderView`（含明细与提交/支付/发货/签收/取消审计字段） |
| 分页列表 | `PageSalesOrderQuery(status, customerName, from, to, page, size)` | `Page<SalesOrderListItemView>` |

- `SalesOrderQueryRepositoryImpl` 使用 MyBatis-Plus 分页与联表，按 `created_at DESC, id DESC` 排序
- 详情查询：主表 + 明细一次查出后在内存组装，避免 N+1
- 分页 `status` 为字符串等值匹配，取值为六个新状态枚举名

## 5. 并发与幂等

| 问题 | 方案 |
| --- | --- |
| 同一订单并发支付/发货/取消 | 聚合状态守卫 + `t_sales_order.version` 乐观锁；更新影响行数为 0 时抛并发冲突（409） |
| 非待支付状态支付 | Handler 预检直接 409，不调用库存；并发窗口内由事务内守卫兜底 |
| 重复支付/发货/签收/提交 | 语义幂等：状态不允许时直接拒绝（409），不会重复触发状态变更 |

## 6. 数据库设计

```sql
CREATE TABLE t_sales_order (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    order_no        VARCHAR(32)   NOT NULL,
    customer_id     BIGINT        NULL,
    customer_name   VARCHAR(128)  NOT NULL,
    warehouse_id    BIGINT        NOT NULL,
    reservation_no  VARCHAR(32)   NULL,
    status          VARCHAR(20)   NOT NULL,
    total_amount    DECIMAL(18,2) NOT NULL,
    submit_by       BIGINT        NULL,
    submit_at       DATETIME      NULL,
    pay_by          BIGINT        NULL,
    pay_at          DATETIME      NULL,
    ship_by         BIGINT        NULL,
    ship_at         DATETIME      NULL,
    sign_by         BIGINT        NULL,
    sign_at         DATETIME      NULL,
    cancel_by       BIGINT        NULL,
    cancel_at       DATETIME      NULL,
    version         INT           NOT NULL DEFAULT 0,
    deleted         TINYINT       NOT NULL DEFAULT 0,
    created_at      DATETIME      NOT NULL,
    updated_at      DATETIME      NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_status_customer_created (status, customer_name, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE t_sales_order_item (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    order_id       BIGINT        NOT NULL,
    product_id     BIGINT        NOT NULL,
    product_name   VARCHAR(128)  NOT NULL,
    quantity       DECIMAL(18,4) NOT NULL,
    unit_price     DECIMAL(18,2) NOT NULL,
    amount         DECIMAL(18,2) NOT NULL,
    deleted        TINYINT       NOT NULL DEFAULT 0,
    created_at     DATETIME      NOT NULL,
    updated_at     DATETIME      NOT NULL,
    PRIMARY KEY (id),
    KEY idx_order_id (order_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
```

- DDL 落在 `erp-order-starter/src/main/resources/schema.sql`，`spring.sql.init.mode=always`
- 明细随聚合根整体写入（先按 `order_id` 删除再插入），无独立乐观锁
- `CREATE TABLE IF NOT EXISTS` 不会修改已存在的表：开发环境旧表需 `DROP TABLE t_sales_order` 后重启重建（无存量数据，不提供迁移脚本）

## 7. 接口契约

统一响应体 `ApiResponse<T>`：`{ "code": 0, "message": "ok", "data": ... }`。

### 7.1 创建销售订单 `POST /api/sales-orders` → 201

```json
{
  "customerId": 3001,
  "customerName": "示例客户",
  "warehouseId": 1,
  "items": [
    { "productId": 2001, "productName": "螺丝", "quantity": 100, "unitPrice": 2.50 }
  ]
}
```

响应 `data`：`{ "id": 1, "orderNo": "SO20261110000001" }`

### 7.2 修改销售订单 `PUT /api/sales-orders/{id}` → 200

请求体同创建；非 CREATED → 409。

### 7.3 提交 `POST /api/sales-orders/{id}/submit` → 200

请求体：`{ "operatorId": 9001 }`；语义为「提交订单进入待支付」；非 CREATED → 409。

### 7.4 标记已支付 `POST /api/sales-orders/{id}/pay` → 200

请求体：`{ "operatorId": 9001 }`；非 PENDING_PAYMENT → 409（预检，不调用库存）；库存预留失败 → 502（code 50201），状态保持 PENDING_PAYMENT。

### 7.5 发货 `POST /api/sales-orders/{id}/ship` → 200

请求体：`{ "operatorId": 9002 }`；非 PAID → 409。

### 7.6 签收 `POST /api/sales-orders/{id}/sign` → 200

请求体：`{ "operatorId": 9001 }`；非 SHIPPED → 409。

### 7.7 取消 `POST /api/sales-orders/{id}/cancel` → 200

请求体：`{ "operatorId": 9001 }`；CREATED / PENDING_PAYMENT / PAID → 200（PAID 释放库存预留，释放失败不阻断）；SHIPPED / SIGNED / CANCELLED → 409。

### 7.8 删除 `DELETE /api/sales-orders/{id}` → 204

无请求体；非 CREATED → 409。

### 7.9 详情 `GET /api/sales-orders/{id}` → 200

```json
{
  "id": 1,
  "orderNo": "SO20261110000001",
  "customerName": "示例客户",
  "warehouseId": 1,
  "status": "PAID",
  "totalAmount": 250.00,
  "items": [
    { "productId": 2001, "productName": "螺丝", "quantity": 100, "unitPrice": 2.50, "amount": 250.00 }
  ],
  "submitBy": 9001, "submitAt": "2026-11-10T10:00:00",
  "payBy": 9001, "payAt": "2026-11-10T10:05:00",
  "shipBy": null, "shipAt": null,
  "signBy": null, "signAt": null,
  "cancelBy": null, "cancelAt": null,
  "createdAt": "2026-11-10T09:00:00",
  "updatedAt": "2026-11-10T10:05:00"
}
```

### 7.10 分页列表 `GET /api/sales-orders?status=PAID&customerName=示例&from=...&to=...&page=1&size=10` → 200

`data`：`{ "records": [...], "total": 30, "page": 1, "size": 10 }`，按创建时间倒序。

## 8. 异常与错误码

| 场景 | 异常 | HTTP | code |
| --- | --- | --- | --- |
| 明细为空 / 数量非法 | `InvalidSalesOrderException` | 400 | 40001 |
| 参数校验失败 | `IllegalArgumentException` / `MethodArgumentNotValidException` | 400 | 40002 / 40003 |
| 状态不允许流转 | `SalesOrderStatusException` | 409 | 40901 |
| 乐观锁冲突 | 领域异常包装 | 409 | 40902 |
| 订单不存在 | `SalesOrderNotFoundException` | 404 | 40401 |
| 库存预留失败 | `InventoryOperationException` | 502 | 50201 |

## 9. 测试策略

| 层级 | 覆盖内容 | 对应验收 |
| --- | --- | --- |
| 领域单测（22 个） | 每个合法流转的目标状态与审计字段；非法流转矩阵（跳级/回退/重复取消/终态操作） | AC-2、AC-4、AC-6、AC-9、AC-11、AC-13、AC-16、AC-17、AC-19 |
| Handler 单测 | pay 预留成功/失败路径、非待支付状态预检 409 且不调用库存端口、ship/sign/cancel 守卫与审计字段（Mockito mock Repository） | AC-1、AC-3、AC-5、AC-7、AC-8、AC-9、AC-10、AC-12、AC-14、AC-15、AC-18 |
| 接口集成测试 | 状态流转矩阵：合法流转 200、非法流转 409、订单不存在 404（真实 MySQL + MockMvc，库存端口 mock） | AC-1~AC-21 |
| 架构测试 | `ArchitectureTest`：包依赖方向、Controller 注入、QueryHandler 事务、领域异常继承 | — |

## 10. 追溯矩阵

| 需求 | 设计元素 | 验收 |
| --- | --- | --- |
| FR-1 | `SalesOrderEntity.create`、`CreateSalesOrderHandler` | AC-1, AC-2 |
| FR-2 | `SalesOrderEntity.modify`、`ModifySalesOrderHandler` | AC-3, AC-4 |
| FR-3 | `SalesOrderEntity.submit`、`SubmitSalesOrderHandler` | AC-5, AC-6 |
| FR-4 | `SalesOrderEntity.pay`、`PaySalesOrderHandler` + `PaySalesOrderTransaction`、`InventoryPort` | AC-7, AC-8, AC-9 |
| FR-5 | `SalesOrderEntity.ship`、`ShipSalesOrderHandler` | AC-10, AC-11 |
| FR-6 | `SalesOrderEntity.sign`、`SignSalesOrderHandler` | AC-12, AC-13 |
| FR-7 | `SalesOrderEntity.cancel`、`CancelSalesOrderHandler` + `CancelSalesOrderTransaction` | AC-14, AC-15, AC-16, AC-17 |
| FR-8 | `SalesOrderEntity.delete`、`DeleteSalesOrderHandler` | AC-18, AC-19 |
| FR-9 | `GetSalesOrderQueryHandler`、`SalesOrderView` | AC-20 |
| FR-10 | `PageSalesOrderQueryHandler` | AC-21 |

## 11. 风险

| 编号 | 风险 | 应对 |
| --- | --- | --- |
| D-R1 | 高并发下乐观锁冲突 | 冲突返回 409，由调用方重试 |
| D-R2 | 出库对接 | 本期不做，SHIPPED 状态预留对接点（库存扣减后续迭代） |
| D-R3 | 客户/商品快照与主数据不一致 | 本期接受，展示以快照为准 |
| D-R4 | 幽灵预留（预留成功但支付事务失败/并发取消） | 库存侧 `expire_at` 超时自动释放兜底，无新增补偿逻辑 |
