package com.example.erp.domain.inventory.model;

import com.example.erp.domain.inventory.exception.InvalidStockTransferException;

import java.math.BigDecimal;

/**
 * 调拨单明细（值对象），隶属于调拨单聚合。
 *
 * 不变量：quantity > 0。
 */
public class StockTransferItem {

    private final Long productId;
    private final String productName;
    private final BigDecimal quantity;  // 4 位小数

    protected StockTransferItem() {
        this.productId = null;
        this.productName = null;
        this.quantity = null;
    }

    public StockTransferItem(Long productId, String productName, BigDecimal quantity) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidStockTransferException("调拨数量必须大于 0");
        }
        this.productId = productId;
        this.productName = productName;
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
}
