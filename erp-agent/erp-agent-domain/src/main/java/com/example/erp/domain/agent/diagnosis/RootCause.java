package com.example.erp.domain.agent.diagnosis;

/**
 * 根因结论。
 */
public enum RootCause {
    /** 订单已确认但尚未发货 */
    ORDER_NOT_SHIPPED,
    /** 物流运输延迟 */
    LOGISTICS_DELAYED,
    /** 货物到仓但仓库未完成入库 */
    WAREHOUSE_PENDING_INBOUND,
    /** 仓库入库被拒 */
    WAREHOUSE_INBOUND_REJECTED,
    /** 供应商缺货 */
    SUPPLIER_OUT_OF_STOCK,
    /** 正常签收：物流已到仓、仓库已完成入库、供应商履约正常 */
    NO_ANOMALY,
    /** 数据矛盾：物流与仓库状态互相冲突 */
    DATA_CONTRADICTION,
    /** 证据缺口：关键工具调用失败，禁止推断 */
    EVIDENCE_GAP,
    /** 现有证据无法定位 */
    UNDETERMINED
}
