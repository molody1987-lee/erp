package com.example.erp.application.supplier.query;

/**
 * 按订单号查询供应商履约状态。
 */
public record GetSupplierFulfillmentQuery(String orderNo) {
}
