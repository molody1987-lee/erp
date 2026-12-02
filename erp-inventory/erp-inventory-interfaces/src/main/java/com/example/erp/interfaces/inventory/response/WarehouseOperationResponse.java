package com.example.erp.interfaces.inventory.response;

import com.example.erp.application.inventory.query.WarehouseOperationView;

/**
 * 仓库作业响应（面向到货诊断）。
 */
public record WarehouseOperationResponse(
        String orderNo,
        Long warehouseId,
        String status,
        String updatedAt
) {
    public static WarehouseOperationResponse from(WarehouseOperationView view) {
        return new WarehouseOperationResponse(
                view.orderNo(),
                view.warehouseId(),
                view.status(),
                view.updatedAt() == null ? null : view.updatedAt().toString());
    }
}
