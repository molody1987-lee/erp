package com.example.erp.infrastructure.agent.tool;

import com.example.erp.domain.agent.diagnosis.OrderStatus;

/**
 * 订单状态工具返回。
 */
public record OrderStatusView(
        String orderNo,
        OrderStatus status,
        String expectedArrival,
        String supplierName
) {
}
