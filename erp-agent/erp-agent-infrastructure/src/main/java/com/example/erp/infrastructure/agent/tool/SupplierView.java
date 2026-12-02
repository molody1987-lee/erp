package com.example.erp.infrastructure.agent.tool;

import com.example.erp.domain.agent.diagnosis.SupplierStatus;

/**
 * 供应商工具返回。
 */
public record SupplierView(
        String supplierCode,
        SupplierStatus status,
        String lastResponseAt
) {
}
