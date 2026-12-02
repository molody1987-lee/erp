package com.example.erp.application.logistics.query;

import java.util.Optional;

/**
 * 物流查询仓储接口（读侧）。
 */
public interface ShipmentQueryRepository {

    Optional<ShipmentView> findByOrderNo(String orderNo);
}
