package com.example.erp.interfaces.order.request;

import jakarta.validation.constraints.NotNull;

/**
 * 发货请求。
 */
public record ShipSalesOrderRequest(
        @NotNull(message = "操作人不能为空")
        Long operatorId
) {
}
