package com.example.erp.interfaces.order.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 修改销售订单请求。
 */
public record ModifySalesOrderRequest(
        Long customerId,

        @NotBlank(message = "客户名称不能为空")
        String customerName,

        @NotNull(message = "仓库不能为空")
        Long warehouseId,

        @NotNull(message = "销售明细不能为空")
        @NotEmpty(message = "销售明细不能为空")
        @Valid
        List<SalesOrderItemRequest> items
) {
}
