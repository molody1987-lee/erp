package com.example.erp.application.gateway.query;

import com.example.erp.application.gateway.port.DeliveryQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 查询仓库作业状态。
 */
@Component
@RequiredArgsConstructor
public class GetWarehouseOperationQueryHandler {

    private final DeliveryQueryPort queryPort;

    public WarehouseOperationView handle(GetWarehouseOperationQuery query) {
        return queryPort.warehouse(query.orderNo());
    }
}
