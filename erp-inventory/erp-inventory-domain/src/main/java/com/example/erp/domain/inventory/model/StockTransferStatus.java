package com.example.erp.domain.inventory.model;

/**
 * 调拨单状态。
 *
 * 状态流转：
 * DRAFT -> CONFIRMED
 * DRAFT -> CANCELLED
 */
public enum StockTransferStatus {

    DRAFT,
    CONFIRMED,
    CANCELLED
}
