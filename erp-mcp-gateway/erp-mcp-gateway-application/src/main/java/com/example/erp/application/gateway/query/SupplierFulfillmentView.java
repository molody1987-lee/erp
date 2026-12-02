package com.example.erp.application.gateway.query;

/**
 * 供应商履约视图。
 */
public record SupplierFulfillmentView(
        String orderNo,
        String supplierCode,
        String supplierName,
        String status,
        String lastResponseAt
) {
}
