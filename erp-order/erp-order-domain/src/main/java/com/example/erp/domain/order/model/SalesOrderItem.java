package com.example.erp.domain.order.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 销售订单明细（值对象），隶属于销售订单聚合。
 */
public class SalesOrderItem {

    private final Long productId;
    private final String productName;
    private final BigDecimal quantity;
    private final BigDecimal unitPrice;
    private final BigDecimal amount;

    protected SalesOrderItem() {
        this.productId = null;
        this.productName = null;
        this.quantity = null;
        this.unitPrice = null;
        this.amount = null;
    }

    public SalesOrderItem(Long productId, String productName, BigDecimal quantity, BigDecimal unitPrice) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("销售数量必须大于0");
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("销售单价不能为负");
        }
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.amount = unitPrice.multiply(quantity).setScale(2, RoundingMode.HALF_UP);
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

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}
