package com.example.erp.interfaces.order.response;

import com.example.erp.application.order.query.SalesOrderItemView;
import com.example.erp.application.order.query.SalesOrderView;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 销售订单详情响应。
 */
public record SalesOrderResponse(
        Long id,
        String orderNo,
        String customerName,
        Long warehouseId,
        String status,
        BigDecimal totalAmount,
        List<Item> items,
        Long submitBy,
        LocalDateTime submitAt,
        Long payBy,
        LocalDateTime payAt,
        Long shipBy,
        LocalDateTime shipAt,
        Long signBy,
        LocalDateTime signAt,
        Long cancelBy,
        LocalDateTime cancelAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public record Item(
            Long productId,
            String productName,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal amount
    ) {
    }

    public static SalesOrderResponse from(SalesOrderView view) {
        List<Item> items = view.items().stream()
                .map(i -> new Item(i.productId(), i.productName(),
                        i.quantity(), i.unitPrice(), i.amount()))
                .toList();
        return new SalesOrderResponse(
                view.id(),
                view.orderNo(),
                view.customerName(),
                view.warehouseId(),
                view.status(),
                view.totalAmount(),
                items,
                view.submitBy(),
                view.submitAt(),
                view.payBy(),
                view.payAt(),
                view.shipBy(),
                view.shipAt(),
                view.signBy(),
                view.signAt(),
                view.cancelBy(),
                view.cancelAt(),
                view.createdAt(),
                view.updatedAt());
    }
}
