package com.example.erp.domain.inventory.model;

/**
 * 入库单状态。
 *
 * 状态流转：
 * DRAFT -> CONFIRMED
 * DRAFT -> CANCELLED
 * CONFIRMED / CANCELLED 为终态
 */
public enum StockInboundStatus {

    DRAFT,
    CONFIRMED,
    CANCELLED
}
