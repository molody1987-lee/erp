package com.example.erp.interfaces.inventory.request;

/**
 * 释放锁定请求。
 */
public record ReleaseReservationRequest(
        Long operatorId,
        String reason
) {
}
