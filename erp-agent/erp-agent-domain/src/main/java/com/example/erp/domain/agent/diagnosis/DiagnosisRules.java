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
        return RootCause.UNDETERMINED;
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
