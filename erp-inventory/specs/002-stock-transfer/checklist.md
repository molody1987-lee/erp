# 库存调拨 合并前检查清单

> 每一条都是硬性门禁，不满足则不允许合并。在 MR 描述中附上勾选结果。

## 1. 规格完整性

- [ ] `spec.md` 状态为「已批准」
- [ ] FR-1 ~ FR-8 均有对应 AC（AC-1 ~ AC-10）
- [ ] 验收标准可自动化验证或有人工验证步骤
- [ ] 范围外事项已列出（审批流、在途库存、分步执行）
- [ ] 风险 R-1（依赖 001 余额模型）已确认处理方式

## 2. 需求覆盖

- [ ] 每个 FR 都能对应到至少一个已完成任务
- [ ] 没有超出 spec 范围的改动
- [ ] 实现过程中发现的规则变化已回写 `spec.md` 第 9 节

## 3. 工程约束（AGENTS.md）

- [ ] `StockTransferEntity` 构造器为 `protected`，仅通过 `create/reconstruct` 创建
- [ ] 状态变更只暴露 `confirm()` / `cancel()`，无 setter
- [ ] 不变量（源目标仓不同、明细非空、数量 > 0、状态流转）在聚合内校验
- [ ] 余额变更通过 `StockBalanceEntity.decrease/increase`，未直接写 SQL 改数量
- [ ] 一个用例一个 Command + Handler；Handler 只编排
- [ ] 确认 Handler 标注 `@Transactional`，两仓余额与单据在同一事务
- [ ] QueryHandler 无 `@Transactional`、不注入写侧 Repository
- [ ] `StockTransferView` → `Response` 单向转换
- [ ] 数量使用 `BigDecimal`（4 位小数）
- [ ] 乐观锁 `@Version`、逻辑删除 `@TableLogic` 已配置
- [ ] 分页使用 MyBatis-Plus `Page`，未在内存分页

## 4. 测试

- [ ] 领域测试覆盖 AC-2（非法数量）、AC-3（源目标相同）、AC-6/AC-8（非法状态流转）
- [ ] `StockBalanceEntity.decrease` 覆盖余额不足与恰好为 0 的边界
- [ ] `ConfirmStockTransferHandlerTest` 覆盖成功、库存不足、重复确认、并发冲突
- [ ] 集成测试验证确认后两仓余额同时变化、失败时整体回滚
- [ ] `mvn clean test` 全绿

## 5. 交付

- [ ] `schema.sql` 含 2 张新表及索引（`uk_transfer_no`、`idx_source_status_created`、`idx_target_created`）
- [ ] 接口示例请求/响应已补充
- [ ] 确认/取消操作有操作人与时间审计字段
- [ ] 回滚方案：删除新增表与接口，余额仅受已确认单据影响
