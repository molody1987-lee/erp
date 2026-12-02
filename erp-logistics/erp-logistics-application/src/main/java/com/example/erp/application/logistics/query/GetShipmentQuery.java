package com.example.erp.application.logistics.query;

/**
 * 按订单号查询物流轨迹。
 */
public record GetShipmentQuery(String orderNo) {
}
