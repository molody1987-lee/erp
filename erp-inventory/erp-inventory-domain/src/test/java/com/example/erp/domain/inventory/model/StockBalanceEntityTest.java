package com.example.erp.domain.inventory.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 库存余额聚合领域测试。
 * 覆盖 tasks.md T-2 的 increase/decrease 行为。
 */
class StockBalanceEntityTest {

    private StockBalanceEntity freshBalance() {
        return StockBalanceEntity.createIfAbsent(1L, 2001L);
    }

    @Test
    void 初始化余额为0() {
        StockBalanceEntity balance = freshBalance();

        assertThat(balance.getWarehouseId()).isEqualTo(1L);
        assertThat(balance.getProductId()).isEqualTo(2001L);
        assertThat(balance.getQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void 累加库存应正确更新() {
        StockBalanceEntity balance = freshBalance();
        balance.increase(new BigDecimal("10.0000"));
        balance.increase(new BigDecimal("5.5000"));

        assertThat(balance.getQuantity()).isEqualByComparingTo(new BigDecimal("15.5000"));
    }

    @Test
    void 扣减库存应正确更新() {
        StockBalanceEntity balance = freshBalance();
        balance.increase(new BigDecimal("10.0000"));
        balance.decrease(new BigDecimal("3.0000"));

        assertThat(balance.getQuantity()).isEqualByComparingTo(new BigDecimal("7.0000"));
    }

    @Test
    void 扣减后余额恰好为0应成功() {
        StockBalanceEntity balance = freshBalance();
        balance.increase(new BigDecimal("3.0000"));

        balance.decrease(new BigDecimal("3.0000"));

        assertThat(balance.getQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void 余额不足时扣减应抛异常() {
        StockBalanceEntity balance = freshBalance();
        balance.increase(new BigDecimal("2.0000"));

        assertThatThrownBy(() -> balance.decrease(new BigDecimal("5.0000")))
                .isInstanceOf(StockBalanceEntity.InsufficientStockException.class)
                .hasMessageContaining("库存不足");
    }

    @Test
    void 累加值为0应抛异常() {
        StockBalanceEntity balance = freshBalance();

        assertThatThrownBy(() -> balance.increase(BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 累加值为负应抛异常() {
        StockBalanceEntity balance = freshBalance();

        assertThatThrownBy(() -> balance.increase(new BigDecimal("-1.0000")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
