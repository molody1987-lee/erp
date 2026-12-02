package com.example.erp.application.order.command;

import java.util.List;

/**
 * 修改销售订单命令。
 */
public record ModifySalesOrderCommand(
        Long id,
        Long customerId,
        String customerName,
        Long warehouseId,
        List<SalesOrderItemCommand> items
) {
}
