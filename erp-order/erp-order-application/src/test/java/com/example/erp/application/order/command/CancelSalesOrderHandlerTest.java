package com.example.erp.application.order.command;

import com.example.erp.application.order.port.InventoryPort;
import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.domain.order.model.SalesOrderItem;
import com.example.erp.domain.order.model.SalesOrderStatus;
import com.example.erp.domain.order.repository.SalesOrderRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 取消订单 Handler 测试：已支付订单取消时释放库存预留。
 */
@ExtendWith(MockitoExtension.class)
class CancelSalesOrderHandlerTest {

    @Mock
    private SalesOrderRepository repository;

    @Mock
    private InventoryPort inventoryPort;

    @Mock
    private CancelSalesOrderTransaction transaction;

    @InjectMocks
    private CancelSalesOrderHandler handler;

    private static SalesOrderEntity orderWithStatus(SalesOrderStatus status, String reservationNo) {
        List<SalesOrderItem> items = List.of(
                new SalesOrderItem(1L, "商品A", new BigDecimal("2"), new BigDecimal("10.00")));
        return SalesOrderEntity.reconstruct(
                1L, "SO20261112000001", 100L, "客户A", 10L, reservationNo, status,
                items, new BigDecimal("20.00"),
                null, null,
                null, null, null, null, null, null,
                null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);
    }

    @Test
    @DisplayName("取消已支付订单：有预留单号则释放库存")
    void cancel_should_release_reservation_for_paid_order() {
        when(transaction.cancel(1L, 99L)).thenReturn("RES-001");

        handler.handle(new CancelSalesOrderCommand(1L, 99L));

        verify(inventoryPort).release(eq("RES-001"), any(InventoryPort.ReleaseRequest.class));
    }

    @Test
    @DisplayName("取消创建/待支付订单：无预留单号不调库存释放")
    void cancel_should_not_release_without_reservation() {
        when(transaction.cancel(1L, 99L)).thenReturn(null);

        handler.handle(new CancelSalesOrderCommand(1L, 99L));

        verify(inventoryPort, never()).release(any(), any());
    }

    @Test
    @DisplayName("订单不存在：不释放库存，抛 404 异常")
    void cancel_should_throw_when_order_missing() {
        when(transaction.cancel(1L, 99L))
                .thenThrow(new SalesOrderNotFoundException("销售订单不存在：1"));

        assertThatThrownBy(() -> handler.handle(new CancelSalesOrderCommand(1L, 99L)))
                .isInstanceOf(SalesOrderNotFoundException.class);

        verify(inventoryPort, never()).release(any(), any());
    }
}
