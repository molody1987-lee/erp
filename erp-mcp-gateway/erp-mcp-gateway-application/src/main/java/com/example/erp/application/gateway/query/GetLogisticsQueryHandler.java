package com.example.erp.application.gateway.query;

import com.example.erp.application.gateway.port.DeliveryQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 查询物流轨迹。
 */
@Component
@RequiredArgsConstructor
public class GetLogisticsQueryHandler {

    private final DeliveryQueryPort queryPort;

    public LogisticsView handle(GetLogisticsQuery query) {
        return queryPort.logistics(query.orderNo());
    }
}
