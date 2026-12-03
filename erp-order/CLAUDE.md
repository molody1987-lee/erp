# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 项目定位

`erp-order` 是 ERP 多仓库中的「订单」限界上下文服务，当前聚焦销售订单（Sales Order）生命周期。工程约束以仓库根目录 `../AGENTS.md` 为准；本文件只补充快速上手所需的命令与架构概览。

## 常用命令

所有命令均在 `/Users/lihui/workspace/erp/erp-order` 或其子目录执行。

```bash
# 编译并运行全部测试（默认会执行测试）
mvn -f erp-order/pom.xml clean verify

# 快速编译，不运行测试（只有 -Pfast 才能跳过测试）
mvn -f erp-order/pom.xml -Pfast clean package

# 仅运行销售订单相关测试
mvn -f erp-order/pom.xml test -Dtest='*SalesOrder*'

# 运行单个测试类（示例：架构约束测试在 starter 模块）
mvn -f erp-order/pom.xml -pl erp-order-starter test -Dtest=ArchitectureTest

# 启动服务（需 MySQL 已启动并存在数据库 erp_order）
mvn -f erp-order/erp-order-starter/pom.xml spring-boot:run
```

服务默认监听 `8081`，数据库配置在 `erp-order-starter/src/main/resources/application.yml`，可通过环境变量覆盖：

- `SPRING_DATASOURCE_URL`
- `SPRING_DATASOURCE_USERNAME`
- `SPRING_DATASOURCE_PASSWORD`
- `INVENTORY_BASE_URL`（下游库存服务，默认 `http://localhost:8082`）

## 技术栈

- JDK 25、Spring Boot 3.5.x、Maven 多模块
- MySQL 8.x（字符集 `utf8mb4`）
- MyBatis-Plus 3.5.x、`map-underscore-to-camel-case: true`
- Lombok、MapStruct、`spring-boot-starter-validation`
- Spring Cloud OpenFeign（对接 `erp-inventory` 库存预留）
- JUnit 5 + Mockito + AssertJ

表结构通过 `erp-order-starter/src/main/resources/schema.sql` 维护，`spring.sql.init.mode=always` 会在启动时执行。

## 模块与分层

```
erp-order/                              # 聚合 POM（packaging=pom）
├── erp-order-domain/                   # 领域层：只依赖 JDK + Lombok
├── erp-order-application/              # 应用层：命令/查询侧、View/Result、Port
├── erp-order-infrastructure/           # 出站适配层：PO、Mapper、Converter、Repository 实现、Feign 适配
├── erp-order-interfaces/               # 入站适配层：Controller、Request/Response、全局异常处理
└── erp-order-starter/                  # 启动模块：main 类、application.yml、Bean 装配、架构测试
```

依赖方向：`interfaces → application → domain ← infrastructure`。

## 当前领域：销售订单

聚合根为 `SalesOrderEntity`，状态机（履约驱动）：

```
CREATED ──submit()──▶ PENDING_PAYMENT ──pay()──▶ PAID ──ship()──▶ SHIPPED ──sign()──▶ SIGNED
   │                       │                     │
   └────────cancel()───────┴─────────────────────┘──▶ CANCELLED
```

- 创建/修改时校验：明细至少 1 条、数量 > 0、单价 ≥ 0。
- 只有 `CREATED` 可修改/提交/删除。
- 取消仅 `CREATED` / `PENDING_PAYMENT` / `PAID` 允许；`SHIPPED` / `SIGNED` 不可取消；`CANCELLED` 不可重复取消；`SIGNED` / `CANCELLED` 为终态。
- 标记已支付时触发库存预留（Inventory-first：事务外预留、事务内落状态）；预留前先做状态预检（非 `PENDING_PAYMENT` 直接 409，不调用库存）；预留失败返回 502 且状态保持 `PENDING_PAYMENT`；`PAID` 取消时释放预留（失败仅记日志，库存侧超时兜底）。
- 金额与数量使用 `BigDecimal`。
- 业务单号前缀 `SO`，格式 `SO{yyyyMMdd}{6位序号}`，由 `OrderNoGenerator`（application）+ `OrderNoSequenceAdapter`（infrastructure）生成。

## CQRS 用例映射

| 用例 | 写 Command + Handler | 读 Query + QueryHandler |
| --- | --- | --- |
| 创建 | `CreateSalesOrderCommand` → `CreateSalesOrderHandler` | — |
| 修改 | `ModifySalesOrderCommand` → `ModifySalesOrderHandler` | — |
| 提交（进入待支付） | `SubmitSalesOrderCommand` → `SubmitSalesOrderHandler` | — |
| 标记已支付 | `PaySalesOrderCommand` → `PaySalesOrderHandler` + `PaySalesOrderTransaction` | — |
| 发货 | `ShipSalesOrderCommand` → `ShipSalesOrderHandler` | — |
| 签收 | `SignSalesOrderCommand` → `SignSalesOrderHandler` | — |
| 取消 | `CancelSalesOrderCommand` → `CancelSalesOrderHandler` + `CancelSalesOrderTransaction` | — |
| 删除 | `DeleteSalesOrderCommand` → `DeleteSalesOrderHandler` | — |
| 详情查询 | — | `GetSalesOrderQuery` → `GetSalesOrderQueryHandler` |
| 分页列表 | — | `PageSalesOrderQuery` → `PageSalesOrderQueryHandler` |

写 Handler 只做「加载聚合 → 调用聚合方法 → 保存」的编排；涉及远程库存调用的 pay/cancel 由独立 Transaction Bean 承担本地事务（AGENTS §6.3/§6.4），其余写 Handler 标注 `@Transactional`；读 QueryHandler 不标注 `@Transactional`。

## HTTP 端点

统一响应体 `ApiResponse<T>`（`{ code, message, data }`），统一前缀 `/api/sales-orders`：

- `POST /api/sales-orders` → 201，返回 `{ id, orderNo }`
- `PUT /api/sales-orders/{id}` → 200
- `POST /api/sales-orders/{id}/submit` → 200
- `POST /api/sales-orders/{id}/pay` → 200
- `POST /api/sales-orders/{id}/ship` → 200
- `POST /api/sales-orders/{id}/sign` → 200
- `POST /api/sales-orders/{id}/cancel` → 200
- `DELETE /api/sales-orders/{id}` → 204
- `GET /api/sales-orders/{id}` → 200
- `GET /api/sales-orders?status=&customerName=&from=&to=&page=&size=` → 200

状态不允许的写操作返回 409；明细校验失败返回 400；订单不存在返回 404；库存预留失败返回 502（code 50201）。

## 测试策略

- 领域层测试：纯 JUnit，不启动 Spring。
- 写侧 Handler 测试：Mockito mock `SalesOrderRepository`，覆盖成功与异常路径。
- 读侧：集成测试（需真实 MySQL 或 Testcontainers）。
- 架构约束：`ArchitectureTest`（`erp-order-starter/src/test/java/...`）以可执行方式校验 AGENTS.md 的包级/语义约束。

## 关键文件速查

- 工程约束：`../AGENTS.md`
- 规格/设计/任务：`specs/001-sales-order/{spec,design,tasks}.md`
- 数据库脚本：`erp-order-starter/src/main/resources/schema.sql`
- 启动配置：`erp-order-starter/src/main/resources/application.yml`
- 主类：`erp-order-starter/src/main/java/com/example/erp/ErpOrderApplication.java`
