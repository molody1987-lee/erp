package com.example.erp.application.inventory.command;

import java.math.BigDecimal;

/**
 * 入库单明细命令（嵌套在 CreateStockInboundCommand 中）。
 */
public record StockInboundItemCommand(
        Long productId,
        String productName,
        BigDecimal quantity,
        BigDecimal unitPrice
) {
}
