package com.example.erp.application.inventory.query;

import java.time.LocalDateTime;

public record PageStockTransferQuery(
        Long sourceWarehouseId,
        Long targetWarehouseId,
        String status,
        LocalDateTime from,
        LocalDateTime to,
        int page,
        int size
) {}
