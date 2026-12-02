package com.example.erp.interfaces.inventory.request;

import java.math.BigDecimal;

public record StockTransferItemRequest(
        Long productId,
        String productName,
        BigDecimal quantity
) {}
