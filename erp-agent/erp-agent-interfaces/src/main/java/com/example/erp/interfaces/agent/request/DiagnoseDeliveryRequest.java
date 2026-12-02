package com.example.erp.interfaces.agent.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 到货异常诊断请求。
 */
public record DiagnoseDeliveryRequest(
        @NotBlank(message = "订单号不能为空") String orderNo,
        @NotNull(message = "操作人不能为空") Long operatorId,
        String question
) {
}
