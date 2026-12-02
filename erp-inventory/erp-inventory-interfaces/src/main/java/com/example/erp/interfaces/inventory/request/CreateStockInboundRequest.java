package com.example.erp.interfaces.inventory.request;

import java.util.List;

/**
 * 创建入库单草稿请求体。
 */
public record CreateStockInboundRequest(
        Long supplierId,
        String supplierName,
        Long warehouseId,
        List<StockInboundItemRequest> items
) {
}
