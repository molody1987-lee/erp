package com.example.erp.infrastructure.agent.client;

/**
 * 采购单精简视图（只取诊断需要的字段）。
 */
public record PurchaseOrderDTO(String orderNo, String supplierName, String status) {
}
