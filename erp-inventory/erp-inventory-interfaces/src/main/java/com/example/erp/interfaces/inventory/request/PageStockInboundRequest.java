package com.example.erp.interfaces.inventory.request;

import java.time.LocalDateTime;

/**
 * 分页查询入库单列表请求参数。
 */
public record PageStockInboundRequest(
        Long warehouseId,
        String status,
        LocalDateTime from,
        LocalDateTime to,
        int page,
        int size
) {
}
