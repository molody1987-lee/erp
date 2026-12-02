package com.example.erp.application.inventory.query;

import com.example.erp.domain.inventory.exception.StockTransferNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GetStockTransferQueryHandler {

    private final StockTransferQueryRepository queryRepository;

    public StockTransferView handle(GetStockTransferQuery query) {
        return queryRepository.findById(query.id())
                .orElseThrow(() -> new StockTransferNotFoundException(query.id()));
    }
}
