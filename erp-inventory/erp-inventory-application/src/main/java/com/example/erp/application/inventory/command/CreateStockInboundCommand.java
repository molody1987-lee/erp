package com.example.erp.application.inventory.command;

import java.util.List;

/**
 * 创建入库单草稿。
 * 一个用例 = 一个 Command，使用 record，只包含执行所需字段。
 */
public record CreateStockInboundCommand(
        Long supplierId,
        String supplierName,
        Long warehouseId,
        List<StockInboundItemCommand> items
) {
}
