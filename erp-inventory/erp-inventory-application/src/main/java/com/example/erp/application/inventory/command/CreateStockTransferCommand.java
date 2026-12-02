package com.example.erp.application.inventory.command;

import java.util.List;

public record CreateStockTransferCommand(
        Long sourceWarehouseId,
        Long targetWarehouseId,
        List<StockTransferItemCommand> items
) {
}
