package com.example.erp.infrastructure.gateway.client;

public record WarehouseOperationDTO(
        String orderNo,
        Long warehouseId,
        String status,
        String updatedAt
) {
}
