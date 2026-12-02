package com.example.erp.application.supplier.query;

import com.example.erp.domain.supplier.exception.SupplierFulfillmentNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 按订单号查询供应商履约状态。
 */
@Component
@RequiredArgsConstructor
public class GetSupplierFulfillmentQueryHandler {

    private final SupplierFulfillmentQueryRepository queryRepository;

    public SupplierFulfillmentView handle(GetSupplierFulfillmentQuery query) {
        return queryRepository.findByOrderNo(query.orderNo())
                .orElseThrow(() -> new SupplierFulfillmentNotFoundException(
                        "供应商履约记录不存在：" + query.orderNo()));
    }
}
