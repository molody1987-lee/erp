package com.example.erp.application.inventory.query;

import java.time.LocalDateTime;

/**
 * 仓库作业读模型（面向到货诊断场景）。
 *
 * status 取值：PENDING_INBOUND / INBOUND / REJECTED。
 */
public record WarehouseOperationView(
        String orderNo,
        Long warehouseId,
        String status,
        LocalDateTime updatedAt
) {
}
