package com.example.erp.application.inventory.query;

import java.math.BigDecimal;

public record StockTransferItemView(
        Long productId,
        String productName,
        BigDecimal quantity
) {}
