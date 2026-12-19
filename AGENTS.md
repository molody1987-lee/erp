# AGENTS.md — ERP 项目工程约束

本文件是本仓库的强制工程约束，所有新增/修改代码必须遵守。若与现有代码冲突，以本文件为准；发现冲突应先修正代码，不得以"历史写法"为由绕过。

## 1. 技术栈基线

- JDK 25、Spring Boot 3.5.x
- 构建：Maven 多模块。根 `pom.xml` 为聚合器（`packaging=pom`）；每个限界上下文一个服务目录，服务内部按层拆 5 个 Maven 模块：`{svc}-domain` / `{svc}-application` / `{svc}-infrastructure` / `{svc}-interfaces` / `{svc}-starter`
- 层间依赖必须通过 pom `<dependency>` 强制，禁止多模块服务把各层混在同一 `src/main/java`
- 依赖与插件版本只在根 pom 的 `<properties>` / `dependencyManagement` 维护，子模块禁止覆盖版本号
- MySQL 8.x，字符集 `utf8mb4`
- 持久化：MyBatis-Plus 3.5.x（`mybatis-plus-spring-boot3-starter`）
- Lombok、MapStruct、`spring-boot-starter-validation`
- 测试：JUnit 5 + Mockito + `spring-boot-starter-test`

禁止引入 MyBatis-Plus 以外的 ORM（JPA/Hibernate）、禁止引入与 CQRS 冲突的通用 CRUD 框架。

## 2. 分层与依赖方向（洋葱架构 + CQRS）

```
erp-{context}/                        # 服务根（packaging=pom），对应一个限界上下文
├── erp-{context}-domain/             # 领域层：聚合、实体、值对象、领域异常、Repository 接口（只依赖 JDK + Lombok）
├── erp-{context}-application/        # 应用层：命令侧 + 查询侧（只依赖 domain）
│   └── com/example/erp/application/{context}/
│       ├── command/                  # 写侧：Command、Handler
│       ├── query/                    # 读侧：Query、QueryHandler、View、QueryRepository 接口
│       └── result/                   # 命令执行结果
├── erp-{context}-infrastructure/     # 出站适配层：PO、Mapper、Converter、Repository 实现、Query 实现、配置（依赖 domain + application）
├── erp-{context}-interfaces/         # 入站适配层：Controller、Request、Response（只依赖 application）
└── erp-{context}-starter/            # 启动模块：main 类、application.yml、Bean 装配（依赖全部四层）
```

依赖方向只能是：`interfaces → application → domain ← infrastructure`，由 Maven 模块间的 `<dependency>` 声明强制，禁止把多层混在同一模块内靠包约定约束。

- `domain` 模块的 pom 只允许 JDK 与 Lombok，不得依赖 Spring、MyBatis-Plus、Jackson 或任何其他层。
- `application` 不得依赖 `infrastructure`，只能依赖接口。
- 跨层传递只能用领域对象、Command/Query、View/Result，禁止传 PO。

## 3. CQRS 硬性约束

### 3.1 写侧（Command）

1. 一个用例 = 一个 `XxxCommand` + 一个 `XxxHandler`，不得合并多个用例到一个 Handler。
2. `Command` 使用 `record`，不可变，只包含执行该用例所需的字段；禁止包含 PO、Entity、View、Request。
3. Handler 命名固定为 `XxxHandler`（如 `CreatePurchaseOrderHandler`），使用 `@Component` + `@RequiredArgsConstructor` 构造注入。
4. 写方法必须标注 `@Transactional`，返回 `XxxResult` record 或 `void`。
5. Handler 只做编排：加载聚合 → 调用聚合业务方法 → 保存。禁止在 Handler 中写业务规则判断。
6. 写侧禁止返回读模型（View）、禁止返回 PO；创建类操作最多返回主键与业务编号（通过 `XxxResult`）。
7. 禁止在写侧直接注入 `XxxQueryRepository`，业务校验依赖聚合不变量，"读后写"校验必须通过 `XxxRepository.findById` 加载聚合完成。
8. 写侧禁止使用 `update ... set` 之类的批量直改 SQL 绕过聚合。

### 3.2 读侧（Query）

1. 一个查询场景 = 一个 `XxxQuery` + 一个 `XxxQueryHandler`，查询对象用 `record`。
2. `XxxQueryRepository` 接口定义在 `application/{context}/query`，实现放在 `infrastructure/{context}/query`。
3. 查询返回 `XxxView`（扁平只读 DTO，record），禁止返回聚合、Entity、PO。
4. QueryHandler 不得标注 `@Transactional`，不得注入写侧 `XxxRepository`，不得产生任何写操作。
5. 读侧可绕过领域模型，直接使用 MyBatis-Plus 查询、联表、聚合计算，允许为性能做冗余字段。
6. View 按读场景定义，不强行跨场景复用；列表视图与详情视图可以不同。
7. 分页查询必须使用 MyBatis-Plus `Page`，禁止在内存中分页。
8. 读侧禁止 N+1 查询：子集合批量查询后在内存组装，或在 SQL 中一次关联。

### 3.3 读写边界

- 同一张表允许同时被写侧 `XxxRepository` 和读侧 `XxxQueryRepository` 访问。
- 默认不做事件驱动/最终一致性；如需引入领域事件或读模型同步，必须先单独设计评审。
- 禁止读侧复用写侧仓储做"查聚合再转 View"，除非该查询确实需要领域行为。

## 4. 领域层约束

1. 聚合根命名 `XxxEntity`，构造器 `protected`，只能通过静态工厂创建：
   - `create(...)`：新对象，初始化默认状态；
   - `reconstruct(...)`：仅限仓储层从持久化数据重建。
2. 状态变更必须通过聚合业务方法（如 `modify`、`submit`、`cancel`、`delete`），禁止暴露 setter 或直接改状态字段。
3. 不变量（状态流转、必填、范围）在聚合内校验，抛领域异常；领域异常统一继承 `DomainException`。
4. getter 返回不可变集合（`Collections.unmodifiableList`），禁止把内部集合直接暴露。
5. `domain` 包内禁止出现：Spring/MyBatis 注解、`@Data`、PO、DTO、Request/Response、`@Transactional`。
6. 金额统一使用 `BigDecimal`，禁止 `double`/`float`。

## 5. 持久化约束（MyBatis-Plus + MySQL）

1. PO 命名 `XxxPO`，位于 `infrastructure/{context}/persistence/po`，使用 `@TableName("t_xxx")`。
2. 表名、字段名使用 snake_case；依赖全局配置 `map-underscore-to-camel-case: true`，PO 字段用 camelCase。
3. 主键统一 `Long` + `@TableId(type = IdType.AUTO)`。
4. 乐观锁必须使用 `@Version Integer version`，且 `MybatisPlusInterceptor` 中注册 `OptimisticLockerInnerInterceptor`；更新失败必须视为并发冲突并抛出异常。
5. 逻辑删除必须使用 `@TableLogic Integer deleted`（1 删除 / 0 未删除），禁止物理删除；禁止手写 `deleted = ?` 条件。
6. Mapper 命名 `XxxMapper`，继承 `BaseMapper<XxxPO>`，只允许放自定义 SQL 方法，禁止在 Mapper 中写业务逻辑。
7. 聚合与 PO 的转换集中在 `XxxPersistenceConverter`（MapStruct），禁止在 Handler/Controller 中散落映射代码。
8. `XxxRepositoryImpl` 负责聚合与 PO 的编排，多表写入（如明细先删后插）必须在同一事务内完成。
9. 查询条件必须使用 `LambdaQueryWrapper`/`LambdaUpdateWrapper`，禁止硬编码字段名字符串。
10. Controller、Application 层禁止直接使用 Mapper 或 PO。
11. 表结构变更只通过 `schema.sql` / 迁移脚本维护，禁止依赖 MyBatis-Plus 自动建表。
12. 分页必须走数据库分页，禁止 `selectList` 后内存截取。
13. 业务单号（订单号、入库单号等）的序号必须基于持久化数据生成，禁止使用进程内计数器或随机数；生成逻辑在 application 层声明 `XxxNoSequencePort` 端口，实现放在 infrastructure，从已存在单号的最大序号推导或使用数据库序列表。多实例部署必须使用数据库序列表或分布式 ID，不得只依赖 JVM 内同步。

## 6. 事务约束

1. `@Transactional` 只允许出现在 Application 层写方法或 Repository 实现的多表操作上。
2. 禁止在 Controller、Domain 对象上加 `@Transactional`。
3. 事务内禁止远程调用、消息发送、文件 IO 等长耗时操作。
4. 事务方法不能被同类内部调用（避免代理失效）；必要时拆分到独立 Bean。

## 7. 接口层约束

1. 每个服务必须配置 `server.servlet.context-path` 作为模块前缀（如 `/agent`、`/order`、`/inventory`），用于网关按路径分流；Controller 只声明资源路径，禁止再写 `/api` 段，资源名使用复数 kebab-case。
2. 统一响应体 `ApiResponse<T>`；创建返回 `201`，删除返回 `204`，其余 `200`。
3. `Request`/`Response` 与 `Command`/`View` 严格分离，全部使用 `record`；校验注解（`@NotNull`、`@Valid`）只加在 Request。
4. Controller 只做协议转换（Request → Command、View → Response）和调用 Handler，禁止写业务逻辑。
5. 异常统一由 `GlobalExceptionHandler` 转换，Controller 内禁止 `try-catch`。
6. 禁止把 PO、Entity、View 直接作为 HTTP 返回体。
7. 禁止在 Controller 中注入 Mapper、Repository 或 `JdbcTemplate`。

## 8. 命名约定

| 层 | 类型 | 后缀 | 示例 |
| --- | --- | --- | --- |
| interfaces | 请求/响应 | `Request` / `Response` | `CreatePurchaseOrderRequest` |
| application | 命令 | `Command` | `SubmitPurchaseOrderCommand` |
| application | 命令处理器 | `Handler` | `SubmitPurchaseOrderHandler` |
| application | 结果 | `Result` | `CreatePurchaseOrderResult` |
| application | 查询 | `Query` | `GetPurchaseOrderQuery` |
| application | 查询处理器 | `QueryHandler` | `GetPurchaseOrderQueryHandler` |
| application | 读模型 | `View` | `PurchaseOrderView` |
| application | 查询仓储 | `QueryRepository` | `PurchaseOrderQueryRepository` |
| domain | 聚合根 | `Entity` | `PurchaseOrderEntity` |
| domain | 仓储接口 | `Repository` | `PurchaseOrderRepository` |
| infrastructure | 持久化对象 | `PO` | `PurchaseOrderPO` |
| infrastructure | Mapper | `Mapper` | `PurchaseOrderMapper` |
| infrastructure | 转换器 | `Converter` | `PurchaseOrderPersistenceConverter` |
| infrastructure | 仓储实现 | `RepositoryImpl` | `PurchaseOrderRepositoryImpl` |

包名全部小写，按限界上下文再分层：`{layer}.{context}.{concern}`。

## 9. 测试约束

1. 领域测试为纯 JUnit，不启动 Spring 上下文。
2. CommandHandler 测试使用 Mockito mock `XxxRepository`，覆盖成功与领域异常路径。
3. 读侧不写单元测试，用集成测试覆盖（真实 MySQL 或 Testcontainers）。
4. 测试方法名使用 `should_xxx_when_yyy`，断言使用 AssertJ 或 JUnit 原生断言。
5. 新增聚合业务方法必须补充对应的领域测试。
6. 默认构建（`mvn verify`）必须执行测试；跳过测试只能显式使用 `mvn -Pfast`，CI 禁止 `-DskipTests`、`-Dmaven.test.skip`。

## 10. 禁止事项清单

- 在 `domain` 中出现框架注解或持久化对象。
- 在 Controller/QueryHandler 中写业务规则或修改数据。
- 写侧 Handler 返回 View，或读侧注入写侧 Repository。
- 跨层传递 PO，或在 Application 层出现 MyBatis-Plus API。
- 使用物理删除、绕过 `@Version` 的更新、在内存中分页。
- 使用 `double` 表示金额、使用 `LocalDateTime.now()` 之外的非统一时间来源（审计字段由统一策略维护）。
- 为一个简单用例引入事件总线、CQRS 框架或多余抽象。
