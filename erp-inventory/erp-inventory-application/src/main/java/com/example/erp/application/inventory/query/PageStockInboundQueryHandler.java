package com.example.erp.application.inventory.query;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 分页查询入库单列表。
 *
 * QueryHandler 不标注 @Transactional，不注入写侧 Repository。
 */
@Component
@RequiredArgsConstructor
public class PageStockInboundQueryHandler {

    private final StockInboundQueryRepository queryRepository;

    public PageResult<StockInboundListItemView> handle(PageStockInboundQuery query) {
        return queryRepository.page(
                query.warehouseId(), query.status(),
                query.from(), query.to(),
                query.page(), query.size());
    }
}
