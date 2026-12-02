package com.example.erp.application.inventory.query;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PageStockTransferQueryHandler {

    private final StockTransferQueryRepository queryRepository;

    public PageResult<StockTransferListItemView> handle(PageStockTransferQuery query) {
        return queryRepository.page(
                query.sourceWarehouseId(), query.targetWarehouseId(),
                query.status(), query.from(), query.to(),
                query.page(), query.size());
    }
}
