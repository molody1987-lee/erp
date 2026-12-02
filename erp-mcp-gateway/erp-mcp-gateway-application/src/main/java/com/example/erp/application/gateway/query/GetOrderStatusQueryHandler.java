package com.example.erp.application.gateway.query;

import com.example.erp.application.gateway.port.DeliveryQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 查询采购订单状态。
 */
@Component
@RequiredArgsConstructor
public class GetOrderStatusQueryHandler {

    private final DeliveryQueryPort queryPort;

    public OrderStatusView handle(GetOrderStatusQuery query) {
        return queryPort.order(query.orderNo());
    }
}
