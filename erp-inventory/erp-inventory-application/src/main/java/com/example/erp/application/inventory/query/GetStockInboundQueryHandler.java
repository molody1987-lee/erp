package com.example.erp.application.inventory.query;

import com.example.erp.domain.inventory.exception.StockInboundNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 按 ID 查询入库单详情。
 *
 * QueryHandler 不标注 @Transactional，不注入写侧 Repository。
 */
@Component
@RequiredArgsConstructor
public class GetStockInboundQueryHandler {

    private final StockInboundQueryRepository queryRepository;

    public StockInboundView handle(GetStockInboundQuery query) {
        return queryRepository.findById(query.id())
                .orElseThrow(() -> new StockInboundNotFoundException(query.id()));
    }
}
