package com.example.erp.domain.inventory.model;

import com.example.erp.domain.inventory.exception.InvalidStockInboundException;
import com.example.erp.domain.inventory.exception.StockInboundStatusException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 入库单聚合领域测试（纯 JUnit，不启动 Spring）。
 * 覆盖 tasks.md T-1 的 AC-2/AC-4/AC-7。
 */
class StockInboundEntityTest {

    private StockInboundEntity draftInbound() {
        return StockInboundEntity.create(
                "SI20261110000001",
                1001L, "示例供应商",
                1L,
                List.of(new StockInboundItem(2001L, "螺丝", new BigDecimal("5.0000"), new BigDecimal("2.50"))),
                9001L);
    }

    @Test
    void 创建入库单应为草稿状态且金额正确() {
        StockInboundEntity inbound = draftInbound();

        assertThat(inbound.getStatus()).isEqualTo(StockInboundStatus.DRAFT);
        assertThat(inbound.getItems()).hasSize(1);
        // totalAmount = 5 × 2.50 = 12.50
        assertThat(inbound.getTotalAmount()).isEqualByComparingTo(new BigDecimal("12.50"));
    }

    @Test
    void 草稿入库单可以确认() {
        StockInboundEntity inbound = draftInbound();

        inbound.confirm(9001L);

        assertThat(inbound.getStatus()).isEqualTo(StockInboundStatus.CONFIRMED);
        assertThat(inbound.getConfirmedBy()).isEqualTo(9001L);
        assertThat(inbound.getConfirmedAt()).isNotNull();
    }

    @Test
    void 已确认入库单不能重复确认() {
        StockInboundEntity inbound = draftInbound();
        inbound.confirm(9001L);

        assertThatThrownBy(() -> inbound.confirm(9002L))
                .isInstanceOf(StockInboundStatusException.class);
    }

    @Test
    void 已确认入库单不能取消() {
        StockInboundEntity inbound = draftInbound();
        inbound.confirm(9001L);

        assertThatThrownBy(() -> inbound.cancel(9002L))
                .isInstanceOf(StockInboundStatusException.class);
    }

    @Test
    void 草稿入库单可以取消() {
        StockInboundEntity inbound = draftInbound();

        inbound.cancel(9001L);

        assertThat(inbound.getStatus()).isEqualTo(StockInboundStatus.CANCELLED);
        assertThat(inbound.getCancelledBy()).isEqualTo(9001L);
    }

    @Test
    void 已取消入库单不能确认() {
        StockInboundEntity inbound = draftInbound();
        inbound.cancel(9001L);

        assertThatThrownBy(() -> inbound.confirm(9002L))
                .isInstanceOf(StockInboundStatusException.class);
    }

    @Test
    void 空明细不能创建入库单() {
        assertThatThrownBy(() -> StockInboundEntity.create(
                "SI002", 1001L, "供应商A", 1L, List.of(), null))
                .isInstanceOf(InvalidStockInboundException.class)
                .hasMessageContaining("明细不能为空");
    }

    @Test
    void 数量为0的明细不能创建() {
        assertThatThrownBy(() -> new StockInboundItem(
                2001L, "螺丝", BigDecimal.ZERO, new BigDecimal("2.50")))
                .isInstanceOf(InvalidStockInboundException.class)
                .hasMessageContaining("数量必须大于 0");
    }

    @Test
    void 单价为负的明细不能创建() {
        assertThatThrownBy(() -> new StockInboundItem(
                2001L, "螺丝", new BigDecimal("1.0000"), new BigDecimal("-1.00")))
                .isInstanceOf(InvalidStockInboundException.class)
                .hasMessageContaining("单价不能为负");
    }
}
