package com.example.erp.interfaces.order.request;

import jakarta.validation.constraints.NotNull;

/**
 * 取消销售订单请求。
 */
public record CancelSalesOrderRequest(
        @NotNull(message = "操作人不能为空")
        Long operatorId
) {
}
