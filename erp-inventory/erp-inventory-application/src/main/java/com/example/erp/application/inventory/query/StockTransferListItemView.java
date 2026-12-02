package com.example.erp.application.inventory.query;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record StockTransferListItemView(
        Long id,
        String transferNo,
        Long sourceWarehouseId,
        Long targetWarehouseId,
        String status,
        BigDecimal totalQuantity,
        LocalDateTime confirmedAt,
        LocalDateTime createdAt
) {}
