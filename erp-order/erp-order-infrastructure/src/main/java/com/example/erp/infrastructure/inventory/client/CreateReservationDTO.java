package com.example.erp.infrastructure.inventory.client;

import java.math.BigDecimal;
import java.util.List;

/**
 * 创建锁定请求 DTO（给 OpenFeign 调 erp-inventory）。
 * 注意：此 DTO 定义在 erp-order，与 inventory 侧独立，跨服务不共享 interfaces 包类。
 */
public record CreateReservationDTO(
        String sourceType,
        Long sourceId,
        String sourceNo,
        Long warehouseId,
        Long operatorId,
        List<ReservationItemDTO> items
) {
    public record ReservationItemDTO(
            Long productId,
            String productName,
            BigDecimal quantity
    ) {
    }
}
