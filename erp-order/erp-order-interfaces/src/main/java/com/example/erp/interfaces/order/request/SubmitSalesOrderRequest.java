package com.example.erp.interfaces.order.request;

import jakarta.validation.constraints.NotNull;

/**
 * 提交销售订单请求。
 */
public record SubmitSalesOrderRequest(
        @NotNull(message = "操作人不能为空")
        Long operatorId
) {
}
