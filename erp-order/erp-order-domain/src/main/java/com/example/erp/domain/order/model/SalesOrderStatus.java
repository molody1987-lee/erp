package com.example.erp.domain.order.model;

/**
 * 销售订单状态。
 *
 * 状态流转（每状态只允许特定流转）：
 * CREATED -> PENDING_PAYMENT -> PAID -> SHIPPED -> SIGNED
 * CREATED / PENDING_PAYMENT / PAID -> CANCELLED
 */
public enum SalesOrderStatus {

    /** 创建 */
    CREATED,

    /** 待支付 */
    PENDING_PAYMENT,

    /** 已支付 */
    PAID,

    /** 已发货 */
    SHIPPED,

    /** 已签收 */
    SIGNED,

    /** 已取消 */
    CANCELLED
}
