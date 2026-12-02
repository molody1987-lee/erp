package com.example.erp.application.supplier.query;

import com.example.erp.domain.supplier.model.SupplierFulfillmentStatus;

import java.time.LocalDateTime;

/**
 * 供应商履约读模型。
 */
public record SupplierFulfillmentView(
        String orderNo,
        String supplierCode,
        String supplierName,
        SupplierFulfillmentStatus status,
        LocalDateTime lastResponseAt
) {
}
