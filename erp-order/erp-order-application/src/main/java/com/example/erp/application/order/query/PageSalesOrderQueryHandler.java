package com.example.erp.application.order.query;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PageSalesOrderQueryHandler {

    private final SalesOrderQueryRepository queryRepository;

    public PageResult<SalesOrderListItemView> handle(PageSalesOrderQuery query) {
        return queryRepository.page(
                query.status(), query.customerName(),
                query.from(), query.to(),
                query.page(), query.size());
    }
}
