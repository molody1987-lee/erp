package com.example.erp.application.gateway.query;

import com.example.erp.application.gateway.port.DeliveryQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 查询供应商履约状态。
 */
@Component
@RequiredArgsConstructor
public class GetSupplierFulfillmentQueryHandler {

    private final DeliveryQueryPort queryPort;

    public SupplierFulfillmentView handle(GetSupplierFulfillmentQuery query) {
        return queryPort.supplier(query.orderNo());
    }
}
