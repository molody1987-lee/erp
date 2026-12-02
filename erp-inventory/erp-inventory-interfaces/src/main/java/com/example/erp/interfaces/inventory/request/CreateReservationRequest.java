package com.example.erp.interfaces.inventory.request;

import java.math.BigDecimal;
import java.util.List;

/**
 * 创建锁定请求（erp-order 通过 OpenFeign 调用）。
 */
public record CreateReservationRequest(
        String sourceType,
        Long sourceId,
        String sourceNo,
        Long warehouseId,
        Long operatorId,
        List<CreateReservationItemRequest> items
) {
    public record CreateReservationItemRequest(
            Long productId,
            String productName,
            BigDecimal quantity
    ) {
    }
}
