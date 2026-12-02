# 采购入库 任务拆解（示例）

> 每条任务都标注对应需求编号；任务粒度以「一个人一天内可完成并验证」为准。
> 技术方案见 [design.md](./design.md)，实现细节以该文件为准。

## 1. 任务清单

| 编号 | 任务 | 对应需求 | 依赖 | 完成标准 | 状态 |
| --- | --- | --- | --- | --- | --- |
| T-1 | 领域模型：`StockInboundEntity` + `StockInboundItem` 值对象，实现 create/confirm/cancel 与不变量校验 | FR-1, FR-2, FR-4 | 无 | 领域单测覆盖 AC-2/AC-4/AC-7 | 待开始 |
| T-2 | 领域模型：`StockBalanceEntity` 增加 `increase` 方法，校验非负与乐观锁版本 | FR-2 | 无 | 领域单测通过 | 待开始 |
| T-3 | 写用例：`CreateStockInboundCommand` + Handler | FR-1 | T-1 | Handler 单测（成功 + 明细为空异常） | 待开始 |
| T-4 | 写用例：`ConfirmStockInboundCommand` + Handler（含幂等与并发冲突） | FR-2, FR-3 | T-1, T-2 | 单测覆盖 AC-3/AC-4/AC-5 | 待开始 |
| T-5 | 写用例：`CancelStockInboundCommand` + Handler | FR-4 | T-1 | 单测覆盖 AC-6/AC-7 | 待开始 |
| T-6 | 持久化：3 张表 PO/Mapper/Converter/RepositoryImpl，明细先删后插 | FR-1 | T-1, T-2 | 集成测试通过 | 待开始 |
| T-7 | 读用例：`GetStockInboundQuery` + Handler + View | FR-5 | T-6 | 集成测试覆盖 AC-8 详情部分 | 待开始 |
| T-8 | 读用例：`PageStockInboundQuery` + Handler + 列表 View（数据库分页） | FR-6 | T-6 | 集成测试覆盖 AC-8 | 待开始 |
| T-9 | 接口层：5 个 Request/Response + Controller，状态码 201/200 | FR-1~FR-6 | T-3~T-8 | 接口联调通过 | 待开始 |
| T-10 | `schema.sql`：新增 3 张表（utf8mb4、逻辑删除、版本号、索引） | FR-1, FR-2 | 无 | 脚本可重复执行 | 待开始 |

## 2. 里程碑

| 里程碑 | 包含任务 | 出口条件 |
| --- | --- | --- |
| M1 可写 | T-1, T-2, T-3, T-6, T-10 | 能创建并查到草稿 |
| M2 可确认 | T-4, T-5 | 确认/取消流程与并发测试通过 |
| M3 可交付 | T-7, T-8, T-9 + checklist | 全部 AC 验收通过 |

## 3. 验证命令

```bash
mvn -f erp-inventory/pom.xml clean test
```

## 4. 备注

- 本期不接商品主数据，明细存商品名称快照。
- 并发确认失败统一返回 409，由 `GlobalExceptionHandler` 转换领域冲突异常。
