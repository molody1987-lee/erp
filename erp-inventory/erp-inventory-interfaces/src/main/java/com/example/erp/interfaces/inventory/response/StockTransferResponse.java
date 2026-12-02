package com.example.erp.interfaces.inventory.response;

import com.example.erp.application.inventory.query.StockTransferItemView;
import com.example.erp.application.inventory.query.StockTransferView;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record StockTransferResponse(
        Long id,
        String transferNo,
        Long sourceWarehouseId,
        Long targetWarehouseId,
        String status,
        BigDecimal totalQuantity,
        List<Item> items,
        Long confirmedBy,
        LocalDateTime confirmedAt,
        Long cancelledBy,
        LocalDateTime cancelledAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public record Item(Long productId, String productName, BigDecimal quantity) {}

    public static StockTransferResponse from(StockTransferView view) {
        List<Item> items = view.items().stream()
                .map(i -> new Item(i.productId(), i.productName(), i.quantity()))
                .toList();
        return new StockTransferResponse(
                view.id(), view.transferNo(),
                view.sourceWarehouseId(), view.targetWarehouseId(),
                view.status(), view.totalQuantity(), items,
                view.confirmedBy(), view.confirmedAt(),
                view.cancelledBy(), view.cancelledAt(),
                view.createdAt(), view.updatedAt());
    }
}
