package com.example.erp.application.order.query;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 销售订单详情读模型（面向查询场景，无需加载完整聚合）。
 */
public record SalesOrderView(
        Long id,
        String orderNo,
        String customerName,
        Long warehouseId,
        String status,
        BigDecimal totalAmount,
        List<SalesOrderItemView> items,
        Long submitBy,
        LocalDateTime submitAt,
        Long payBy,
        LocalDateTime payAt,
        Long shipBy,
        LocalDateTime shipAt,
        Long signBy,
        LocalDateTime signAt,
        Long cancelBy,
        LocalDateTime cancelAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
