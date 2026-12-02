package com.example.erp.application.inventory.query;

/**
 * 库存状态码常量：
 * - INBOUND_*：t_stock_inbound.status 的持久化值；
 * - WAREHOUSE_*：对外暴露的仓库作业状态。
 */
public final class InventoryStatusCodes {

    private InventoryStatusCodes() {
    }

    /** 入库单：草稿 */
    public static final String INBOUND_DRAFT = "DRAFT";
    /** 入库单：已确认 */
    public static final String INBOUND_CONFIRMED = "CONFIRMED";
    /** 入库单：已取消 */
    public static final String INBOUND_CANCELLED = "CANCELLED";

    /** 仓库作业：待入库 */
    public static final String WAREHOUSE_PENDING_INBOUND = "PENDING_INBOUND";
    /** 仓库作业：已入库 */
    public static final String WAREHOUSE_INBOUND = "INBOUND";
    /** 仓库作业：入库被拒 */
    public static final String WAREHOUSE_REJECTED = "REJECTED";
}
