package com.example.erp.application.order.query;

import java.time.LocalDateTime;

/**
 * 分页查询销售订单列表。
 */
public record PageSalesOrderQuery(
        String status,
        String customerName,
        LocalDateTime from,
        LocalDateTime to,
        int page,
        int size
) {
}
