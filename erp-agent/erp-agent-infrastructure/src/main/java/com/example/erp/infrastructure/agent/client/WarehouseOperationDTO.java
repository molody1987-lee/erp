package com.example.erp.infrastructure.agent.client;

/**
 * 仓库作业精简视图。
 */
public record WarehouseOperationDTO(
        String orderNo,
        Long warehouseId,
        String status,
        String updatedAt
) {
}
