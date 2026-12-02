package com.example.erp.application.inventory.command;

import java.math.BigDecimal;

public record StockTransferItemCommand(
        Long productId,
        String productName,
        BigDecimal quantity
) {
}
