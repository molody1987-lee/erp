# {特性名称} 技术设计

- 状态：草稿 | 评审中 | 已批准 | 已实现 | 已废弃
- 对应规格：`spec.md`
- 负责人：{姓名}
- 创建日期：{YYYY-MM-DD}
- 最后更新：{YYYY-MM-DD}

> 只写「怎么实现」：领域模型、CQRS 用例、表结构、接口契约、并发策略。
> 需求与验收标准以 `spec.md` 为准，两者冲突时先改规格再改设计。

## 1. 设计目标与约束

- {遵循 AGENTS.md 的关键约束：分层依赖、CQRS 边界、事务位置}
- {本期的技术取舍，如不做事件驱动、不分库分表}

## 2. 分层映射

| 层 | 本特性涉及的元素 |
| --- | --- |
| interfaces | {Controller、Request/Response} |
| application.command | {Command + Handler} |
| application.query | {Query + QueryHandler + View} |
| domain | {聚合、值对象、领域异常、Repository 接口} |
| infrastructure | {PO、Mapper、Converter、RepositoryImpl、QueryRepositoryImpl} |

## 3. 领域模型

### 3.1 {聚合根}

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| {id} | {Long} | {主键} |

行为与不变量：

- `create(...)`：{创建时校验与默认状态}
- `{businessMethod}(...)`：{允许的前置状态、变更结果、异常}
- 不暴露 setter；集合通过不可变视图返回
- `reconstruct(...)` 仅供仓储层使用

### 3.2 {值对象}

{字段、规整规则、相等性判断}

### 3.3 状态机

```
{A} ──{action}──▶ {B}
```

{终态说明、非法流转的处理}

## 4. CQRS 用例设计

### 4.1 写侧

| 用例 | Command | Handler | 事务内动作 |
| --- | --- | --- | --- |
| {用例} | `{XxxCommand}` | `{XxxHandler}` | {加载聚合 → 调业务方法 → 保存} |

- Handler 标注 `@Transactional`，返回 `{XxxResult}` 或 `void`
- 业务规则只在聚合内，Handler 不写判断

### 4.2 读侧

| 查询 | Query | 返回 View |
| --- | --- | --- |
| {场景} | `{XxxQuery}` | `{XxxView}` |

- {分页方式、联表策略、排序规则、避免 N+1 的做法}

## 5. 并发与幂等

| 问题 | 方案 |
| --- | --- |
| {并发场景} | {乐观锁 / 状态校验 / 唯一约束} |
| {重复提交} | {幂等语义与返回约定} |

## 6. 数据库设计

```sql
CREATE TABLE t_{name} (
    id         BIGINT NOT NULL AUTO_INCREMENT,
    -- {业务字段}
    version    INT      NOT NULL DEFAULT 0,
    deleted    TINYINT  NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
```

- {索引与唯一键设计理由}
- {表结构与 spec 第 7 节领域影响的一致性说明}

## 7. 接口契约

### 7.1 {接口名称} `{METHOD} {/api/...}` → {状态码}

请求：

```json
{}
```

响应 `data`：

```json
{}
```

### 7.2 错误码

| 场景 | 异常 | HTTP | code |
| --- | --- | --- | --- |
| {场景} | `{XxxException}` | {400/404/409} | {code} |

统一由 `GlobalExceptionHandler` 转换，Controller 不写 `try-catch`。

## 8. 测试策略

| 层级 | 覆盖内容 | 对应验收 |
| --- | --- | --- |
| 领域单测 | {不变量、状态流转} | {AC-x} |
| Handler 单测 | {成功路径、领域异常} | {AC-x} |
| 集成测试 | {读侧与落库} | {AC-x} |

## 9. 追溯矩阵

| 需求 | 设计元素 | 任务 | 验收 |
| --- | --- | --- | --- |
| FR-1 | {类/方法/表} | T-1 | AC-1 |

## 10. 备选方案与取舍

| 方案 | 结论 | 原因 |
| --- | --- | --- |
| {备选方案} | 采用 / 不采用 | {理由} |

## 11. 风险

| 编号 | 风险 | 应对 |
| --- | --- | --- |
| D-R1 | {技术风险} | {规避或接受} |
