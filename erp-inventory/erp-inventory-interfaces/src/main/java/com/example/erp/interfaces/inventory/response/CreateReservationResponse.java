package com.example.erp.interfaces.inventory.response;

import com.example.erp.application.inventory.result.CreateReservationResult;

/**
 * 创建锁定响应。
 */
public record CreateReservationResponse(
        String reservationNo,
        Long warehouseId,
        Long totalItems
) {
    public static CreateReservationResponse from(CreateReservationResult result) {
        return new CreateReservationResponse(
                result.reservationNo(), result.warehouseId(), result.totalItems());
    }
}
