package com.example.erp.domain.inventory.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 单据锁定明细（值对象）。
 *
 * 记录某个 reservation 下锁了哪个商品多少数量。
 * 按值对象语义：不可变、相等由 productId + quantity 决定。
 */
public class StockReservationItem {

    private final Long productId;
    private final String productName;
    private final BigDecimal quantity;

    public StockReservationItem(Long productId, String productName, BigDecimal quantity) {
        if (productId == null) {
            throw new IllegalArgumentException("商品不能为空");
        }
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("锁定数量必须大于 0");
        }
        this.productId = productId;
        this.productName = productName != null ? productName : "";
        this.quantity = quantity;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        StockReservationItem that = (StockReservationItem) o;
        return Objects.equals(productId, that.productId)
                && quantity.compareTo(that.quantity) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(productId, quantity);
    }
}
