package com.example.erp.interfaces.inventory.request;

import java.math.BigDecimal;

/**
 * 入库单明细请求体（嵌套在 CreateStockInboundRequest 中）。
 */
public record StockInboundItemRequest(
        Long productId,
        String productName,
        BigDecimal quantity,
        BigDecimal unitPrice
) {
}
