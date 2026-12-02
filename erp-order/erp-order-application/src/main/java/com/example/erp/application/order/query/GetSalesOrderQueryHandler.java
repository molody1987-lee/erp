package com.example.erp.application.order.query;

import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GetSalesOrderQueryHandler {

    private final SalesOrderQueryRepository queryRepository;

    public SalesOrderView handle(GetSalesOrderQuery query) {
        return queryRepository.findById(query.id())
                .orElseThrow(() -> new SalesOrderNotFoundException("销售订单不存在：" + query.id()));
    }
}
