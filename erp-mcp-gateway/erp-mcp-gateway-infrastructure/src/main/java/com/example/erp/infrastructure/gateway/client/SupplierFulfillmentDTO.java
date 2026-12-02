package com.example.erp.infrastructure.gateway.client;

public record SupplierFulfillmentDTO(
        String orderNo,
        String supplierCode,
        String supplierName,
        String status,
        String lastResponseAt
) {
}
