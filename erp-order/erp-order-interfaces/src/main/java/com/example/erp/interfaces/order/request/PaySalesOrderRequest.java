package com.example.erp.interfaces.order.request;

import jakarta.validation.constraints.NotNull;

/**
 * 标记已支付请求。
 */
public record PaySalesOrderRequest(
        @NotNull(message = "操作人不能为空")
        Long operatorId
) {
}
