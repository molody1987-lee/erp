package com.example.erp.interfaces.supplier.response;

import com.example.erp.application.supplier.query.SupplierFulfillmentView;

/**
 * 供应商履约响应。
 */
public record SupplierFulfillmentResponse(
        String orderNo,
        String supplierCode,
        String supplierName,
        String status,
        String lastResponseAt
) {
    public static SupplierFulfillmentResponse from(SupplierFulfillmentView view) {
        return new SupplierFulfillmentResponse(
                view.orderNo(),
                view.supplierCode(),
                view.supplierName(),
                view.status().name(),
                view.lastResponseAt() == null ? null : view.lastResponseAt().toString());
    }
}
