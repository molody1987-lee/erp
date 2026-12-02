package com.example.erp.application.order.command;

import java.util.List;

/**
 * 创建销售订单命令。
 */
public record CreateSalesOrderCommand(
        Long customerId,
        String customerName,
        Long warehouseId,
        List<SalesOrderItemCommand> items
) {
}
