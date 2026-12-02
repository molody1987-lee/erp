package com.example.erp.application.logistics.query;

import com.example.erp.domain.logistics.exception.ShipmentNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 按订单号查询物流轨迹。
 */
@Component
@RequiredArgsConstructor
public class GetShipmentQueryHandler {

    private final ShipmentQueryRepository queryRepository;

    public ShipmentView handle(GetShipmentQuery query) {
        return queryRepository.findByOrderNo(query.orderNo())
                .orElseThrow(() -> new ShipmentNotFoundException("物流单不存在：" + query.orderNo()));
    }
}
