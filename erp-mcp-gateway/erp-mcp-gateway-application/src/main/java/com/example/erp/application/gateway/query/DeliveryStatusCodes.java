package com.example.erp.application.gateway.query;

/**
 * 网关对外返回的状态码常量（与下游服务的状态值保持一致）。
 */
public final class DeliveryStatusCodes {

    private DeliveryStatusCodes() {
    }

    /** 物流：无发货记录 */
    public static final String LOGISTICS_NOT_SHIPPED = "NOT_SHIPPED";

    /** 仓库：无入库记录 */
    public static final String WAREHOUSE_NOT_INBOUND = "NOT_INBOUND";
}
