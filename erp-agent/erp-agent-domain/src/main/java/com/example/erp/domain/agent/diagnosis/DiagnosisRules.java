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
     * 数据矛盾：两组事实在同一时刻不可能同时成立。
     *
     * <p>只比较已知字段，null 表示「未查询」，不得当作「否」参与判断；
     * 否则「物流已到仓 + 仓库未查询」会被误判成「已到仓但未入库」。
     */
    public static boolean hasContradiction(DeliveryFacts facts) {
        return arrivedButNotInbound(facts)
                || orderShippedButLogisticsNotShipped(facts)
                || deliveredButLogisticsInTransit(facts)
                || inboundButSupplierNotShipped(facts);
    }

    /**
     * 物流说已到仓，但仓库显示未入库。
     */
    private static boolean arrivedButNotInbound(DeliveryFacts facts) {
        return facts.logisticsStatus() == LogisticsStatus.ARRIVED_AT_WAREHOUSE
                && facts.warehouseStatus() != null
                && facts.warehouseStatus() != WarehouseStatus.INBOUND;
    }

    /**
     * 订单已发货或已签收，物流却显示未发货。
     */
    private static boolean orderShippedButLogisticsNotShipped(DeliveryFacts facts) {
        return (facts.orderStatus() == OrderStatus.SHIPPED
                || facts.orderStatus() == OrderStatus.DELIVERED)
                && facts.logisticsStatus() == LogisticsStatus.NOT_SHIPPED;
    }

    /**
     * 订单已签收，物流却仍显示在途。
     */
    private static boolean deliveredButLogisticsInTransit(DeliveryFacts facts) {
        return facts.orderStatus() == OrderStatus.DELIVERED
                && facts.logisticsStatus() == LogisticsStatus.IN_TRANSIT;
    }

    /**
     * 仓库已入库，供应商却显示未发货。
     */
    private static boolean inboundButSupplierNotShipped(DeliveryFacts facts) {
        return facts.warehouseStatus() == WarehouseStatus.INBOUND
                && facts.supplierStatus() == SupplierStatus.NOT_SHIPPED;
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
     * 必备证据缺口：物流显示已到仓时，必须知道仓库入库状态。
     *
     * 到仓只说明货到了院子，是否完成入库才决定是否正常到货；
     * 缺这一项时即便其它字段能推出某个根因，也不能当作到货结论成立。
     */
    public static boolean hasRequiredEvidenceGap(DeliveryFacts facts) {
        return facts.logisticsStatus() == LogisticsStatus.ARRIVED_AT_WAREHOUSE
                && facts.warehouseStatus() == null;
    }

    /**
     * 证据是否不足：必备证据缺失，或字段缺失导致无法推出确定根因。
     *
     * 只缺字段但已能给出确定根因时（例如只查物流就确认延迟），不算证据缺口，
     * 否则 planner 按需选择工具的能力会被抹平成「永远全量查询」。
     */
    public static boolean isEvidenceInsufficient(DeliveryFacts facts) {
        return hasRequiredEvidenceGap(facts)
                || (hasMissingEvidence(facts) && judge(facts) == RootCause.UNDETERMINED);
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
