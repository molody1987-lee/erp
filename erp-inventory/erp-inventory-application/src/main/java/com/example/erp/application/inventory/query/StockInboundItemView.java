package com.example.erp.application.inventory.query;

import java.math.BigDecimal;

/**
 * 入库单明细读模型（嵌套在 StockInboundView 中）。
 */
public record StockInboundItemView(
        Long productId,
        String productName,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal amount
) {
}
