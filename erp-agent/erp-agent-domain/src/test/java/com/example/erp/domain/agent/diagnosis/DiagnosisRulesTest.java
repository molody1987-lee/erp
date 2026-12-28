package com.example.erp.domain.agent.diagnosis;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DiagnosisRulesTest {

    @Test
    void should_detect_contradiction_when_logistics_arrived_but_warehouse_not_inbound() {
        DeliveryFacts facts = facts(LogisticsStatus.ARRIVED_AT_WAREHOUSE, WarehouseStatus.PENDING_INBOUND);

        assertThat(DiagnosisRules.hasContradiction(facts)).isTrue();
    }

    @Test
    void should_not_detect_contradiction_when_warehouse_inbound() {
        DeliveryFacts facts = facts(LogisticsStatus.ARRIVED_AT_WAREHOUSE, WarehouseStatus.INBOUND);

        assertThat(DiagnosisRules.hasContradiction(facts)).isFalse();
    }

    @Test
    void should_not_detect_contradiction_when_warehouse_unknown() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.SHIPPED,
                LogisticsStatus.ARRIVED_AT_WAREHOUSE,
                null,
                SupplierStatus.NORMAL);

        // 未查询不等于「未入库」，不得据此判定矛盾
        assertThat(DiagnosisRules.hasContradiction(facts)).isFalse();
    }

    @Test
    void should_detect_contradiction_when_order_shipped_but_logistics_not_shipped() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.SHIPPED,
                LogisticsStatus.NOT_SHIPPED,
                WarehouseStatus.NOT_INBOUND,
                SupplierStatus.NORMAL);

        assertThat(DiagnosisRules.hasContradiction(facts)).isTrue();
    }

    @Test
    void should_detect_contradiction_when_order_delivered_but_logistics_in_transit() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.DELIVERED,
                LogisticsStatus.IN_TRANSIT,
                WarehouseStatus.NOT_INBOUND,
                SupplierStatus.NORMAL);

        assertThat(DiagnosisRules.hasContradiction(facts)).isTrue();
    }

    @Test
    void should_detect_contradiction_when_warehouse_inbound_but_supplier_not_shipped() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.CONFIRMED,
                LogisticsStatus.ARRIVED_AT_WAREHOUSE,
                WarehouseStatus.INBOUND,
                SupplierStatus.NOT_SHIPPED);

        assertThat(DiagnosisRules.hasContradiction(facts)).isTrue();
    }

    @Test
    void should_not_detect_contradiction_when_in_transit_without_warehouse_inbound() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.SHIPPED,
                LogisticsStatus.IN_TRANSIT,
                WarehouseStatus.NOT_INBOUND,
                SupplierStatus.NORMAL);

        // 已发货且在途、未入库属于正常流转，不是矛盾
        assertThat(DiagnosisRules.hasContradiction(facts)).isFalse();
    }

    @Test
    void should_mark_evidence_insufficient_when_logistics_arrived_but_warehouse_unknown() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.SHIPPED,
                LogisticsStatus.ARRIVED_AT_WAREHOUSE,
                null,
                SupplierStatus.OUT_OF_STOCK);

        // 已到仓却不知道是否入库，即使供应商状态能单独定根因，也不能当作到货结论成立
        assertThat(DiagnosisRules.hasRequiredEvidenceGap(facts)).isTrue();
        assertThat(DiagnosisRules.isEvidenceInsufficient(facts)).isTrue();
    }

    @Test
    void should_judge_supplier_out_of_stock_when_supplier_has_no_stock() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.CONFIRMED,
                LogisticsStatus.NOT_SHIPPED,
                WarehouseStatus.NOT_INBOUND,
                SupplierStatus.OUT_OF_STOCK);

        assertThat(DiagnosisRules.judge(facts)).isEqualTo(RootCause.SUPPLIER_OUT_OF_STOCK);
    }

    @Test
    void should_judge_logistics_delayed_when_logistics_is_delayed() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.SHIPPED,
                LogisticsStatus.DELAYED,
                WarehouseStatus.NOT_INBOUND,
                SupplierStatus.NORMAL);

        assertThat(DiagnosisRules.judge(facts)).isEqualTo(RootCause.LOGISTICS_DELAYED);
    }

    @Test
    void should_judge_no_anomaly_when_arrived_and_inbound() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.DELIVERED,
                LogisticsStatus.ARRIVED_AT_WAREHOUSE,
                WarehouseStatus.INBOUND,
                SupplierStatus.NORMAL);

        assertThat(DiagnosisRules.judge(facts)).isEqualTo(RootCause.NO_ANOMALY);
    }

    @Test
    void should_not_judge_no_anomaly_when_supplier_evidence_missing() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.DELIVERED,
                LogisticsStatus.ARRIVED_AT_WAREHOUSE,
                WarehouseStatus.INBOUND,
                null);

        assertThat(DiagnosisRules.judge(facts)).isEqualTo(RootCause.UNDETERMINED);
    }

    @Test
    void should_mark_evidence_insufficient_when_field_missing_and_undetermined() {
        DeliveryFacts facts = new DeliveryFacts(
                OrderStatus.CONFIRMED,
                LogisticsStatus.IN_TRANSIT,
                WarehouseStatus.NOT_INBOUND,
                null);

        assertThat(DiagnosisRules.isEvidenceInsufficient(facts)).isTrue();
    }

    @Test
    void should_not_mark_insufficient_when_certain_conclusion_reached_despite_missing_field() {
        DeliveryFacts facts = new DeliveryFacts(
                null,
                LogisticsStatus.DELAYED,
                null,
                null);

        assertThat(DiagnosisRules.isEvidenceInsufficient(facts)).isFalse();
    }

    @Test
    void should_return_block_when_evidence_gap() {
        assertThat(DiagnosisRules.control(true, false, RootCause.SUPPLIER_OUT_OF_STOCK))
                .isEqualTo(ControlSuggestion.BLOCK);
    }

    @Test
    void should_return_block_when_contradiction() {
        assertThat(DiagnosisRules.control(false, true, RootCause.DATA_CONTRADICTION))
                .isEqualTo(ControlSuggestion.BLOCK);
    }

    @Test
    void should_return_auto_when_evidence_complete_and_certain() {
        assertThat(DiagnosisRules.control(false, false, RootCause.LOGISTICS_DELAYED))
                .isEqualTo(ControlSuggestion.AUTO);
    }

    @Test
    void should_return_human_when_root_cause_undetermined() {
        assertThat(DiagnosisRules.control(false, false, RootCause.UNDETERMINED))
                .isEqualTo(ControlSuggestion.HUMAN);
    }

    private static DeliveryFacts facts(LogisticsStatus logisticsStatus, WarehouseStatus warehouseStatus) {
        return new DeliveryFacts(OrderStatus.SHIPPED, logisticsStatus, warehouseStatus, SupplierStatus.NORMAL);
    }
}
