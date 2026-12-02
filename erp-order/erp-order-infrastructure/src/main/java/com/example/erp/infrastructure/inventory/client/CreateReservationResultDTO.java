package com.example.erp.infrastructure.inventory.client;

/**
 * 创建锁定结果 DTO（inventory 侧返回的 data）。
 */
public record CreateReservationResultDTO(
        String reservationNo,
        Long warehouseId,
        Long totalItems
) {
}
