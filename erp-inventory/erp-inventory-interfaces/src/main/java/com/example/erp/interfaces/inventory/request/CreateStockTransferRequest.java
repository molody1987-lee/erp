package com.example.erp.interfaces.inventory.request;

import java.util.List;

public record CreateStockTransferRequest(
        Long sourceWarehouseId,
        Long targetWarehouseId,
        List<StockTransferItemRequest> items
) {}
