package com.example.erp.domain.inventory.model;

import com.example.erp.domain.inventory.exception.InvalidStockTransferException;
import com.example.erp.domain.inventory.exception.StockTransferStatusException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockTransferEntityTest {

    private StockTransferEntity draft() {
        return StockTransferEntity.create(
                "ST20261110000001",
                1L, 2L,
                List.of(new StockTransferItem(2001L, "螺丝", new BigDecimal("5.0000"))),
                9001L);
    }

    @Test
    void 创建应为草稿且数量汇总正确() {
        StockTransferEntity t = draft();

        assertThat(t.getStatus()).isEqualTo(StockTransferStatus.DRAFT);
        assertThat(t.getTotalQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
    }

    @Test
    void 草稿可以确认() {
        StockTransferEntity t = draft();
        t.confirm(9001L);

        assertThat(t.getStatus()).isEqualTo(StockTransferStatus.CONFIRMED);
        assertThat(t.getConfirmedBy()).isEqualTo(9001L);
    }

    @Test
    void 已确认单据不能重复确认() {
        StockTransferEntity t = draft();
        t.confirm(9001L);

        assertThatThrownBy(() -> t.confirm(9002L))
                .isInstanceOf(StockTransferStatusException.class);
    }

    @Test
    void 已确认单据不能取消() {
        StockTransferEntity t = draft();
        t.confirm(9001L);

        assertThatThrownBy(() -> t.cancel(9002L))
                .isInstanceOf(StockTransferStatusException.class);
    }

    @Test
    void 源仓与目标仓相同不能创建() {
        assertThatThrownBy(() -> StockTransferEntity.create(
                "ST002", 1L, 1L,
                List.of(new StockTransferItem(2001L, "螺丝", new BigDecimal("1.0000"))), null))
                .isInstanceOf(InvalidStockTransferException.class)
                .hasMessageContaining("源仓与目标仓不能相同");
    }

    @Test
    void 空明细不能创建() {
        assertThatThrownBy(() -> StockTransferEntity.create(
                "ST003", 1L, 2L, List.of(), null))
                .isInstanceOf(InvalidStockTransferException.class)
                .hasMessageContaining("明细不能为空");
    }

    @Test
    void 数量为0的明细不能创建() {
        assertThatThrownBy(() -> new StockTransferItem(
                2001L, "螺丝", BigDecimal.ZERO))
                .isInstanceOf(InvalidStockTransferException.class)
                .hasMessageContaining("数量必须大于 0");
    }
}
