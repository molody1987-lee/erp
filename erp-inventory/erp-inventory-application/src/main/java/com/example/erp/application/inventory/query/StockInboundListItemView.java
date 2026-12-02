package com.example.erp.application.inventory.query;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 入库单列表项读模型（扁平，用于分页列表，与详情 View 不同）。
 */
public record StockInboundListItemView(
        Long id,
        String orderNo,
        String supplierName,
        Long warehouseId,
        String status,
        BigDecimal totalAmount,
        LocalDateTime confirmedAt,
        LocalDateTime createdAt
) {
}
