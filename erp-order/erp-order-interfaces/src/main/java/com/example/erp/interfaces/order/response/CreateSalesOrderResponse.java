package com.example.erp.interfaces.order.response;

import com.example.erp.application.order.result.CreateSalesOrderResult;

/**
 * 创建销售订单响应。
 */
public record CreateSalesOrderResponse(
        Long id,
        String orderNo
) {
    public static CreateSalesOrderResponse from(CreateSalesOrderResult result) {
        return new CreateSalesOrderResponse(result.id(), result.orderNo());
    }
}
