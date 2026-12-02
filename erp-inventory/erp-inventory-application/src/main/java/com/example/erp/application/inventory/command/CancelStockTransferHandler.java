package com.example.erp.application.inventory.command;

import com.example.erp.domain.inventory.exception.StockTransferNotFoundException;
import com.example.erp.domain.inventory.model.StockTransferEntity;
import com.example.erp.domain.inventory.repository.StockTransferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class CancelStockTransferHandler {

    private final StockTransferRepository transferRepository;

    @Transactional
    public void handle(CancelStockTransferCommand command) {
        StockTransferEntity transfer = transferRepository.findById(command.id())
                .orElseThrow(() -> new StockTransferNotFoundException(command.id()));

        transfer.cancel(command.operatorId());
        transferRepository.save(transfer);
    }
}
