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
