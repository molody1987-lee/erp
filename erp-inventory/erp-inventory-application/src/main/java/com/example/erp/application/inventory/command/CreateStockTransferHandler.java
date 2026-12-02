package com.example.erp.application.inventory.command;

import com.example.erp.application.inventory.TransferNoGenerator;
import com.example.erp.application.inventory.result.CreateStockTransferResult;
import com.example.erp.domain.inventory.model.StockTransferEntity;
import com.example.erp.domain.inventory.model.StockTransferItem;
import com.example.erp.domain.inventory.repository.StockTransferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CreateStockTransferHandler {

    private final StockTransferRepository transferRepository;
    private final TransferNoGenerator transferNoGenerator;

    @Transactional
    public CreateStockTransferResult handle(CreateStockTransferCommand command) {
        List<StockTransferItem> items = command.items().stream()
                .map(c -> new StockTransferItem(c.productId(), c.productName(), c.quantity()))
                .toList();

        StockTransferEntity transfer = StockTransferEntity.create(
                transferNoGenerator.next(),
                command.sourceWarehouseId(), command.targetWarehouseId(),
                items, null);

        Long id = transferRepository.save(transfer);
        return new CreateStockTransferResult(id, transfer.getTransferNo());
    }
}
