package com.example.erp.application.supplier.query;

import java.util.Optional;

/**
 * 供应商履约查询仓储接口（读侧）。
 */
public interface SupplierFulfillmentQueryRepository {

    Optional<SupplierFulfillmentView> findByOrderNo(String orderNo);
}
