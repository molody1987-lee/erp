package com.example.erp.domain.inventory.model;

/**
 * 单据锁定记录状态。
 *
 * OCCUPIED  —— 已锁定，库存被占用，有效
 * CONFIRMED —— 已从锁定转为真实扣减（后续出库单触发 deduct 时进入）
 * CANCELLED —— 已释放回可用（订单取消 / 超时释放 / 任何原因显式释放）
 */
public enum StockReservationStatus {
    OCCUPIED,
    CONFIRMED,
    CANCELLED
}
