package com.example.erp.application.gateway.query;

/**
 * 仓库作业视图。
 */
public record WarehouseOperationView(
        String orderNo,
        Long warehouseId,
        String status,
        String updatedAt
) {
}
