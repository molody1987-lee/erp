package com.example.erp.infrastructure.inventory.client;

/**
 * 释放锁定请求 DTO。
 */
public record ReleaseReservationDTO(
        Long operatorId,
        String reason
) {
}
