package com.example.erp.interfaces.order.request;

import jakarta.validation.constraints.NotNull;

/**
 * 签收请求。
 */
public record SignSalesOrderRequest(
        @NotNull(message = "操作人不能为空")
        Long operatorId
) {
}
