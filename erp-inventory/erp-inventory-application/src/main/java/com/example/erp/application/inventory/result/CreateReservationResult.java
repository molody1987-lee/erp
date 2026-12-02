package com.example.erp.application.inventory.result;

/**
 * 创建锁定记录结果。
 * 返回 reservationNo 供调用方（如 erp-order）关联自己的单据。
 */
public record CreateReservationResult(
        String reservationNo,
        Long warehouseId,
        Long totalItems
) {
}
