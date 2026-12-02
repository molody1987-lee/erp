package com.example.erp.infrastructure.agent.client;

/**
 * 供应商履约精简视图。
 */
public record SupplierFulfillmentDTO(
        String orderNo,
        String supplierCode,
        String supplierName,
        String status,
        String lastResponseAt
) {
}
