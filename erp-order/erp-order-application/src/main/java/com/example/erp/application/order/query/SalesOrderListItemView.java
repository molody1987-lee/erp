package com.example.erp.application.order.query;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 销售订单列表项读模型（轻量）。
 */
public record SalesOrderListItemView(
        Long id,
        String orderNo,
        String customerName,
        Long warehouseId,
        String status,
        BigDecimal totalAmount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
