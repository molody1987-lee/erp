package com.example.erp.application.inventory.command;

import com.example.erp.domain.inventory.exception.StockInboundNotFoundException;
import com.example.erp.domain.inventory.model.StockInboundEntity;
import com.example.erp.domain.inventory.repository.StockInboundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 取消入库单草稿。
 * 只改单据状态，不动库存余额。
 */
@Component
@RequiredArgsConstructor
public class CancelStockInboundHandler {

    private final StockInboundRepository inboundRepository;

    @Transactional
    public void handle(CancelStockInboundCommand command) {
        StockInboundEntity inbound = inboundRepository.findById(command.id())
                .orElseThrow(() -> new StockInboundNotFoundException(command.id()));

        inbound.cancel(command.operatorId());
        inboundRepository.save(inbound);
    }
}
