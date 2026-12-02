# 采购入库 合并前检查清单（示例）

> 示例状态：未勾选，用于演示门禁项；真实需求合并前需逐条确认并在 MR 中附上。

## 1. 规格完整性

- [ ] `spec.md` 状态为「已批准」
- [ ] FR-1 ~ FR-6 均有对应 AC（AC-1 ~ AC-8）
- [ ] 范围外事项已列出（采购订单联动、出库、盘点等）
- [ ] 未决问题 R-1/R-2 已确认处理方式

## 2. 需求覆盖

- [ ] 每个 FR 都能对应到至少一个已完成任务
- [ ] 没有超出 spec 范围的改动
- [ ] 实现过程中发现的规则变化已回写 `spec.md` 第 9 节

## 3. 工程约束（AGENTS.md）

- [ ] `StockInboundEntity` 构造器为 `protected`，仅通过 `create/reconstruct` 创建
- [ ] 状态变更只暴露 `confirm()` / `cancel()`，无 setter
- [ ] 不变量（明细非空、数量 > 0、状态流转）在聚合内校验并抛领域异常
- [ ] 一个用例一个 Command + Handler；Handler 只编排，不写业务规则
- [ ] 写方法标注 `@Transactional`；QueryHandler 无事务、不注入写侧 Repository
- [ ] `StockInboundView` 仅供读侧，`Response` 通过 `from(View)` 单向转换
- [ ] 数量与金额均使用 `BigDecimal`，数量 4 位小数、金额 2 位小数
- [ ] DDL 与 `design.md` 第 6 节一致（字段、索引、唯一键、`version`、`deleted`）
- [ ] 乐观锁 `@Version`、逻辑删除 `@TableLogic` 已配置
- [ ] 分页使用 MyBatis-Plus `Page`，未在内存分页

## 4. 测试

- [ ] 领域测试覆盖 AC-2（非法数量）、AC-4/AC-7（非法状态流转）
- [ ] `ConfirmStockInboundHandlerTest` 覆盖成功、重复确认、并发冲突
- [ ] 读侧集成测试覆盖 AC-8 分页与排序
- [ ] `mvn clean test` 全绿

## 5. 交付

- [ ] `schema.sql` 含 3 张表及必要索引（`(warehouse_id, status, created_at)`）
- [ ] 接口示例请求/响应已补充
- [ ] 确认/取消操作有操作人与时间审计字段
- [ ] 回滚方案：删除新增表与接口，不影响存量数据
