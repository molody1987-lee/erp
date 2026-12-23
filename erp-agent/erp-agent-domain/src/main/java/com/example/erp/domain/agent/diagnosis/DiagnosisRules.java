package com.example.erp.domain.agent.diagnosis;

/**
 * 到货异常诊断规则。
 *
 * 对应三个「必须停下来」的位置：
 * 1. 工具调用失败 → 证据缺口，禁止推断；
 * 2. 数据矛盾 → 标记矛盾，禁止自动处置；
 * 3. 处置动作前 → 只输出建议，必须人工确认（由调用方保证不直接执行）。
 */
public final class DiagnosisRules {

    private DiagnosisRules() {
    }

    /**
     * 物流说已到仓，但仓库显示未入库，视为数据矛盾。
     */
    public static boolean hasContradiction(DeliveryFacts facts) {
        return facts.logisticsStatus() == LogisticsStatus.ARRIVED_AT_WAREHOUSE
                && facts.warehouseStatus() != WarehouseStatus.INBOUND;
    }

    /**
     * 在没有矛盾、没有证据缺口的前提下推断根因。
     */
    public static RootCause judge(DeliveryFacts facts) {
        if (facts.supplierStatus() == SupplierStatus.OUT_OF_STOCK) {
            return RootCause.SUPPLIER_OUT_OF_STOCK;
        }
        if (facts.orderStatus() == OrderStatus.CONFIRMED
                && facts.logisticsStatus() == LogisticsStatus.NOT_SHIPPED) {
            return RootCause.ORDER_NOT_SHIPPED;
        }
        if (facts.logisticsStatus() == LogisticsStatus.DELAYED) {
            return RootCause.LOGISTICS_DELAYED;
        }
        if (facts.warehouseStatus() == WarehouseStatus.PENDING_INBOUND) {
            return RootCause.WAREHOUSE_PENDING_INBOUND;
        }
        if (facts.warehouseStatus() == WarehouseStatus.REJECTED) {
            return RootCause.WAREHOUSE_INBOUND_REJECTED;
        }
        // 正常签收：三项必须同时成立。任一为 null 都不算，避免把「没查到」误判成「正常」
        if (facts.logisticsStatus() == LogisticsStatus.ARRIVED_AT_WAREHOUSE
                && facts.warehouseStatus() == WarehouseStatus.INBOUND
                && facts.supplierStatus() == SupplierStatus.NORMAL) {
            return RootCause.NO_ANOMALY;
        }
        return RootCause.UNDETERMINED;
    }

    /**
     * 事实是否齐全：任一字段为 null 即视为缺失。
     */
    public static boolean hasMissingEvidence(DeliveryFacts facts) {
        return facts.orderStatus() == null
                || facts.logisticsStatus() == null
                || facts.warehouseStatus() == null
                || facts.supplierStatus() == null;
    }

    /**
     * 证据是否不足：字段有缺失，且缺失导致无法推出确定根因。
     *
     * 只缺字段但已能给出确定根因时（例如只查物流就确认延迟），不算证据缺口，
     * 否则 planner 按需选择工具的能力会被抹平成「永远全量查询」。
     */
    public static boolean isEvidenceInsufficient(DeliveryFacts facts) {
        return hasMissingEvidence(facts) && judge(facts) == RootCause.UNDETERMINED;
    }

    /**
     * 证据门禁：决定控制建议。
     */
    public static ControlSuggestion control(boolean evidenceGap, boolean contradiction, RootCause rootCause) {
        if (evidenceGap || contradiction) {
            return ControlSuggestion.BLOCK;
        }
        if (rootCause == RootCause.UNDETERMINED) {
            return ControlSuggestion.HUMAN;
        }
        return ControlSuggestion.AUTO;
    }
}
