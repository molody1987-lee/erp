package com.example.erp.domain.inventory.model;

import com.example.erp.domain.inventory.exception.InvalidStockInboundException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 入库单明细（值对象），隶属于入库单聚合。
 *
 * 不变量：quantity > 0、unitPrice >= 0。
 */
public class StockInboundItem {

    private final Long productId;
    private final String productName;
    private final BigDecimal quantity;  // 4 位小数
    private final BigDecimal unitPrice; // 2 位小数

    protected StockInboundItem() {
        this.productId = null;
        this.productName = null;
        this.quantity = null;
        this.unitPrice = null;
    }

    public StockInboundItem(Long productId, String productName, BigDecimal quantity, BigDecimal unitPrice) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidStockInboundException("入库数量必须大于 0");
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidStockInboundException("入库单价不能为负");
        }
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    /**
     * 计算行金额，2 位小数，HALF_UP 舍入。
     */
    public BigDecimal amount() {
        return quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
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
}
