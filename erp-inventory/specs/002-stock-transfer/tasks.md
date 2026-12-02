# 库存调拨 任务拆解

> 每条任务都标注对应需求编号；任务粒度以「一个人一天内可完成并验证」为准。
> 技术方案见 [design.md](./design.md)，实现细节以该文件为准。

## 1. 任务清单

| 编号 | 任务 | 对应需求 | 依赖 | 完成标准 | 状态 |
| --- | --- | --- | --- | --- | --- |
| T-1 | 领域模型：`StockTransferEntity` + `StockTransferItem`，实现 create/confirm/cancel 与不变量校验 | FR-1, FR-2, FR-4, FR-6 | 无 | 领域单测覆盖 AC-2、AC-3、AC-6、AC-8 | 待开始 |
| T-2 | 余额模型：`StockBalanceEntity.decrease`，余额不足抛 `InsufficientStockException` | FR-2, FR-3 | 001 的 T-2 | 领域单测覆盖 AC-5 与边界值 0 | 待开始 |
| T-3 | 写用例：`CreateStockTransferCommand` + Handler | FR-1, FR-4 | T-1 | Handler 单测（成功 + 源目标相同异常） | 待开始 |
| T-4 | 写用例：`ConfirmStockTransferCommand` + Handler，含明细合并、固定顺序更新、事务回滚 | FR-2, FR-3, FR-5 | T-1, T-2 | 单测覆盖 AC-4、AC-5、AC-6、AC-7 | 待开始 |
| T-5 | 写用例：`CancelStockTransferCommand` + Handler | FR-6 | T-1 | 单测覆盖 AC-8 | 待开始 |
| T-6 | 持久化：`t_stock_transfer` / `t_stock_transfer_item` 的 PO/Mapper/Converter/RepositoryImpl | FR-1 | T-1 | 集成测试通过（明细先删后插） | 待开始 |
| T-7 | 读用例：`GetStockTransferQuery` + Handler + `StockTransferView` | FR-7 | T-6 | 集成测试覆盖 AC-9 | 待开始 |
| T-8 | 读用例：`PageStockTransferQuery` + Handler + 列表 View（数据库分页） | FR-8 | T-6 | 集成测试覆盖 AC-10 | 待开始 |
| T-9 | 接口层：5 组 Request/Response + Controller，状态码 201/200 | FR-1~FR-8 | T-3~T-8 | 接口联调通过 | 待开始 |
| T-10 | `schema.sql`：新增 2 张表（utf8mb4、逻辑删除、版本号、索引） | FR-1, FR-2 | 无 | 脚本可重复执行 | 待开始 |

## 2. 里程碑

| 里程碑 | 包含任务 | 出口条件 |
| --- | --- | --- |
| M1 可创建 | T-1, T-3, T-6, T-10 | 能创建并查询草稿 |
| M2 可确认 | T-2, T-4, T-5 | 确认/取消流程与并发测试通过 |
| M3 可交付 | T-7, T-8, T-9 + checklist | 全部 AC 验收通过 |

## 3. 验证命令

```bash
mvn -f erp-inventory/pom.xml clean test
```

## 4. 备注

- T-2 依赖 001 的余额领域模型；若 001 尚未实现，先完成 001 的 T-2 与本特性的 T-2。
- 确认失败统一返回 409，由 `GlobalExceptionHandler` 转换领域异常。
