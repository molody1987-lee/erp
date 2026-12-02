package com.example.erp.application.inventory.query;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record StockTransferView(
        Long id,
        String transferNo,
        Long sourceWarehouseId,
        Long targetWarehouseId,
        String status,
        BigDecimal totalQuantity,
        List<StockTransferItemView> items,
        Long confirmedBy,
        LocalDateTime confirmedAt,
        Long cancelledBy,
        LocalDateTime cancelledAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
