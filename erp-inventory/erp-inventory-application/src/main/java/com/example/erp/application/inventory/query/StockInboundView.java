package com.example.erp.application.inventory.query;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 入库单详情读模型（面向查询场景）。
 * 只读 DTO，record，禁止返回聚合/Entity/PO。
 */
public record StockInboundView(
        Long id,
        String orderNo,
        String supplierName,
        Long warehouseId,
        String status,
        BigDecimal totalAmount,
        List<StockInboundItemView> items,
        Long confirmedBy,
        LocalDateTime confirmedAt,
        Long cancelledBy,
        LocalDateTime cancelledAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
