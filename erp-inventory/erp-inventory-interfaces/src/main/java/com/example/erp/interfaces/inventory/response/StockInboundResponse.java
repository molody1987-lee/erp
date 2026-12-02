package com.example.erp.interfaces.inventory.response;

import com.example.erp.application.inventory.query.StockInboundItemView;
import com.example.erp.application.inventory.query.StockInboundView;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 入库单详情响应。
 * 由 View → Response 单向转换，嵌套的 Item 是接口层独有的 record，不复用 View。
 */
public record StockInboundResponse(
        Long id,
        String orderNo,
        String supplierName,
        Long warehouseId,
        String status,
        BigDecimal totalAmount,
        List<Item> items,
        Long confirmedBy,
        LocalDateTime confirmedAt,
        Long cancelledBy,
        LocalDateTime cancelledAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public record Item(
            Long productId,
            String productName,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal amount
    ) {}

    public static StockInboundResponse from(StockInboundView view) {
        List<Item> items = view.items().stream()
                .map(i -> new Item(i.productId(), i.productName(), i.quantity(), i.unitPrice(), i.amount()))
                .toList();

        return new StockInboundResponse(
                view.id(), view.orderNo(), view.supplierName(), view.warehouseId(),
                view.status(), view.totalAmount(), items,
                view.confirmedBy(), view.confirmedAt(),
                view.cancelledBy(), view.cancelledAt(),
                view.createdAt(), view.updatedAt());
    }
}
