# Spec Delta

## Purpose

管理销售订单的全生命周期状态流转：订单从创建、提交待支付，到支付、发货、签收完成，或在发货前取消；每个状态只允许特定的流转，保证订单进度可追溯、状态不可跳变或回退。

## ADDED Requirements

### Requirement: 创建销售订单

系统 SHALL 支持创建销售订单，初始状态为 CREATED（创建）；创建时 MUST 校验客户名称、仓库、至少一条明细，且数量 > 0、单价 ≥ 0。

#### Scenario: 创建成功

- **WHEN** 提交客户名称、仓库和有效明细
- **THEN** 返回 201 与新订单的 id、单号，状态为 CREATED

#### Scenario: 明细校验失败

- **WHEN** 明细为空、数量 ≤ 0 或单价 < 0
- **THEN** 返回 400，订单不创建

### Requirement: 修改创建状态的订单

系统 SHALL 允许修改 CREATED 状态的订单（客户、仓库、明细）；非 CREATED 状态 MUST 拒绝修改并返回 409。

#### Scenario: 修改创建状态订单

- **WHEN** CREATED 订单提交修改请求
- **THEN** 返回 200，订单内容更新，状态保持 CREATED

#### Scenario: 修改非创建状态订单

- **WHEN** PENDING_PAYMENT 或更靠后状态的订单提交修改请求
- **THEN** 返回 409，订单内容不变

### Requirement: 提交订单进入待支付

系统 SHALL 支持将 CREATED 状态的订单提交为 PENDING_PAYMENT（待支付），并记录提交人与时间；仅 CREATED 状态允许提交。

#### Scenario: 提交成功

- **WHEN** CREATED 订单执行提交
- **THEN** 返回 200，状态变为 PENDING_PAYMENT，记录提交人与时间

#### Scenario: 重复提交

- **WHEN** PENDING_PAYMENT 订单再次提交
- **THEN** 返回 409，状态不变

### Requirement: 标记已支付并锁定库存

系统 SHALL 支持将 PENDING_PAYMENT 状态的订单标记为 PAID（已支付），记录支付操作人与时间，并向库存服务发起库存预留；预留失败时订单 MUST 保持 PENDING_PAYMENT 以便重试。

#### Scenario: 支付成功

- **WHEN** PENDING_PAYMENT 订单标记已支付且库存预留成功
- **THEN** 返回 200，状态变为 PAID，记录支付人与时间

#### Scenario: 库存预留失败

- **WHEN** PENDING_PAYMENT 订单标记已支付但库存预留失败
- **THEN** 返回 502（code 50201），状态保持 PENDING_PAYMENT

#### Scenario: 非待支付状态支付

- **WHEN** CREATED 或 PAID 订单执行标记已支付
- **THEN** 返回 409，状态不变

### Requirement: 发货

系统 SHALL 支持将 PAID 状态的订单标记为 SHIPPED（已发货），记录操作人与时间；仅 PAID 状态允许发货。

#### Scenario: 发货成功

- **WHEN** PAID 订单执行发货
- **THEN** 返回 200，状态变为 SHIPPED，记录操作人与时间

#### Scenario: 未支付订单发货

- **WHEN** PENDING_PAYMENT 订单执行发货
- **THEN** 返回 409，状态不变

### Requirement: 签收

系统 SHALL 支持将 SHIPPED 状态的订单标记为 SIGNED（已签收），记录操作人与时间；仅 SHIPPED 状态允许签收，SIGNED 为终态。

#### Scenario: 签收成功

- **WHEN** SHIPPED 订单执行签收
- **THEN** 返回 200，状态变为 SIGNED，记录操作人与时间

#### Scenario: 未发货订单签收

- **WHEN** PAID 订单执行签收
- **THEN** 返回 409，状态不变

### Requirement: 取消订单

系统 SHALL 允许取消 CREATED、PENDING_PAYMENT、PAID 状态的订单；SHIPPED、SIGNED 状态 MUST 不可取消；已取消订单重复取消 MUST 返回 409；取消已支付订单时 SHALL 尝试释放库存预留（释放失败不阻断取消，依赖库存侧超时释放兜底），退款在线下处理。

#### Scenario: 取消创建状态订单

- **WHEN** CREATED 订单执行取消
- **THEN** 返回 200，状态变为 CANCELLED，记录取消人与时间

#### Scenario: 取消已支付订单并释放库存

- **WHEN** PAID 订单（已有库存预留）执行取消
- **THEN** 返回 200，状态变为 CANCELLED，并向库存服务释放预留

#### Scenario: 取消已支付订单且库存释放失败

- **WHEN** PAID 订单（已有库存预留）执行取消，库存释放调用失败
- **THEN** 返回 200，状态变为 CANCELLED，仅记录日志（库存预留由库存侧超时自动释放）

#### Scenario: 取消已发货订单

- **WHEN** SHIPPED 订单执行取消
- **THEN** 返回 409，状态不变

#### Scenario: 重复取消

- **WHEN** CANCELLED 订单再次取消
- **THEN** 返回 409，状态不变

### Requirement: 删除创建状态的订单

系统 SHALL 允许删除 CREATED 状态的订单（逻辑删除）；其他状态 MUST 拒绝并返回 409。

#### Scenario: 删除创建状态订单

- **WHEN** CREATED 订单执行删除
- **THEN** 返回 204，订单逻辑删除

#### Scenario: 删除非创建状态订单

- **WHEN** PENDING_PAYMENT 订单执行删除
- **THEN** 返回 409，订单不变

### Requirement: 严格状态流转

系统 MUST 保证状态只沿既定路径流转：CREATED → PENDING_PAYMENT → PAID → SHIPPED → SIGNED，以及 CREATED / PENDING_PAYMENT / PAID → CANCELLED；任何跳过或回退的流转 MUST 拒绝并返回 409。

#### Scenario: 跳级流转被拒绝

- **WHEN** CREATED 订单直接执行发货
- **THEN** 返回 409，状态不变

#### Scenario: 终态流转被拒绝

- **WHEN** SIGNED 订单执行任何状态流转操作
- **THEN** 返回 409，状态保持 SIGNED

### Requirement: 订单详情查询

系统 SHALL 支持按 id 查询订单详情，返回明细、当前状态及提交、支付、发货、签收、取消的操作人与时间。

#### Scenario: 查询详情

- **WHEN** 按 id 查询存在的订单
- **THEN** 返回 200 与完整订单（含明细、状态、各流转审计字段）

### Requirement: 分页列表查询

系统 SHALL 支持按状态（六个新状态取值）、客户名称、时间范围分页查询订单列表。

#### Scenario: 按状态筛选

- **WHEN** 以 PAID 为状态条件分页查询
- **THEN** 返回 200 与状态为 PAID 的订单分页列表，按创建时间倒序
