# {特性名称} 合并前检查清单

> 每一条都是硬性门禁，不满足则不允许合并。在 MR 描述中附上勾选结果。

## 1. 规格完整性

- [ ] `spec.md` 状态为「已批准」
- [ ] 每条 FR 都有至少一条验收标准 AC
- [ ] 验收标准可自动化验证或有人工验证步骤
- [ ] 范围外事项已明确列出

## 2. 需求覆盖

- [ ] 每条 FR 都有对应任务，且任务已完成
- [ ] 没有无需求来源的代码改动
- [ ] 行为变更已同步回写 `spec.md` 并记录变更

## 3. 工程约束（AGENTS.md）

- [ ] 分层依赖方向正确：`interfaces → application → domain ← infrastructure`
- [ ] `domain` 无框架注解、无 PO、无 Spring 依赖
- [ ] 写侧一个用例一个 Command + Handler，标注 `@Transactional`
- [ ] 读侧 QueryHandler 无 `@Transactional`、不依赖写侧 Repository
- [ ] `View → Response` 单向转换，未直接返回 View/PO/Entity
- [ ] 金额用 `BigDecimal`，未使用 `double`
- [ ] 逻辑删除、乐观锁、数据库分页均按规范实现

## 4. 测试

- [ ] 领域不变量有纯 JUnit 单测
- [ ] CommandHandler 有成功路径 + 领域异常路径测试
- [ ] 读侧有集成测试
- [ ] 测试方法命名 `should_xxx_when_yyy`
- [ ] `mvn clean test` 全部通过

## 5. 交付

- [ ] 表结构变更已写入 `schema.sql` / 迁移脚本
- [ ] 接口文档 / 示例请求已更新
- [ ] 日志中无敏感信息
- [ ] 回滚方案已确认
