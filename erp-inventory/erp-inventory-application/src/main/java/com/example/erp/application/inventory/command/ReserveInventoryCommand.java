package com.example.erp.application.inventory.command;

import java.math.BigDecimal;
import java.util.List;

/**
 * 锁定库存命令。
 *
 * 典型来源：销售订单确认。
 * 由调用方（如 erp-order 的 OpenFeign 客户端）构造后传给 CreateReservationHandler。
 */
public record ReserveInventoryCommand(
        String sourceType,
        Long sourceId,
        String sourceNo,
        Long warehouseId,
        Long operatorId,
        List<ReserveItemCommand> items
) {

    public record ReserveItemCommand(
            Long productId,
            String productName,
            BigDecimal quantity
    ) {
    }
}
