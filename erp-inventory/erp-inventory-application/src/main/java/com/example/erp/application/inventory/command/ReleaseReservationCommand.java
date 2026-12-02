package com.example.erp.application.inventory.command;

/**
 * 释放锁定命令。
 *
 * 典型来源：销售订单取消 / 超时自动释放。
 * 由调用方构造后传给 ReleaseReservationHandler。
 */
public record ReleaseReservationCommand(
        String reservationNo,
        Long operatorId,
        String reason
) {
}
