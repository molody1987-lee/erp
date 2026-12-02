package com.example.erp.interfaces.order.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

/**
 * 销售订单明细请求。
 */
public record SalesOrderItemRequest(
        @NotNull(message = "产品ID不能为空")
        Long productId,

        @NotBlank(message = "产品名称不能为空")
        String productName,

        @NotNull(message = "数量不能为空")
        BigDecimal quantity,

        @NotNull(message = "单价不能为空")
        BigDecimal unitPrice
) {
}
