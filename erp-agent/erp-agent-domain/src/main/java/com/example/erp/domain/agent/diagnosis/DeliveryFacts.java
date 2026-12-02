package com.example.erp.domain.agent.diagnosis;

import java.io.Serializable;

/**
 * 根因判断所依赖的事实快照。
 *
 * 任一字段为 null 表示该维度证据缺失（不得据此推断）。
 */
public record DeliveryFacts(
        OrderStatus orderStatus,
        LogisticsStatus logisticsStatus,
        WarehouseStatus warehouseStatus,
        SupplierStatus supplierStatus
) implements Serializable {
}
