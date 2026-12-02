package com.example.erp.application.inventory.query;

import java.time.LocalDateTime;

/**
 * 分页查询入库单列表。
 */
public record PageStockInboundQuery(
        Long warehouseId,
        String status,
        LocalDateTime from,
        LocalDateTime to,
        int page,
        int size
) {
}
