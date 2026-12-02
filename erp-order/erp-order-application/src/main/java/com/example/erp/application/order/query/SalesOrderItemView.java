package com.example.erp.application.order.query;

import java.math.BigDecimal;

/**
 * 销售订单明细读模型。
 */
public record SalesOrderItemView(
        Long productId,
        String productName,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal amount
) {
}
