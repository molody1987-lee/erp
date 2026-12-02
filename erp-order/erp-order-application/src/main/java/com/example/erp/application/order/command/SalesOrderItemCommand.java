package com.example.erp.application.order.command;

import java.math.BigDecimal;

/**
 * 销售订单明细命令。
 */
public record SalesOrderItemCommand(
        Long productId,
        String productName,
        BigDecimal quantity,
        BigDecimal unitPrice
) {
}
