package com.example.erp.application.order.command;

import com.example.erp.application.order.port.InventoryPort;
import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import com.example.erp.domain.order.exception.SalesOrderStatusException;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 标记已支付 Handler 测试（Inventory-first 编排）。
 */
@ExtendWith(MockitoExtension.class)
class PaySalesOrderHandlerTest {

    @Mock
    private SalesOrderRepository repository;

    @Mock
    private InventoryPort inventoryPort;

    @Mock
    private PaySalesOrderTransaction transaction;

    @InjectMocks
    private PaySalesOrderHandler handler;

    private static SalesOrderEntity pendingPaymentOrder() {
        List<SalesOrderItem> items = List.of(
                new SalesOrderItem(1L, "商品A", new BigDecimal("2"), new BigDecimal("10.00")));
        return SalesOrderEntity.reconstruct(
                1L, "SO20261112000001", 100L, "客户A", 10L, null,
                SalesOrderStatus.PENDING_PAYMENT, items, new BigDecimal("20.00"),
                null, null,
                null, null, null, null, null, null,
                null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);
    }

    @Test
    @DisplayName("预留成功后事务内标记已支付，携带预留单号")
    void pay_should_reserve_then_pay_in_transaction() {
        when(repository.findById(1L)).thenReturn(Optional.of(pendingPaymentOrder()));
        when(inventoryPort.reserve(any())).thenReturn("RES-001");
        when(transaction.pay(anyLong(), anyString(), anyLong())).thenReturn("SO20261112000001");

        handler.handle(new PaySalesOrderCommand(1L, 99L));

        verify(inventoryPort).reserve(any());
        verify(transaction).pay(1L, "RES-001", 99L);
    }

    @Test
    @DisplayName("库存预留失败：事务不执行，状态保持待支付")
    void pay_should_not_transact_when_reserve_fails() {
        when(repository.findById(1L)).thenReturn(Optional.of(pendingPaymentOrder()));
        when(inventoryPort.reserve(any())).thenThrow(new IllegalStateException("库存不足"));

        assertThatThrownBy(() -> handler.handle(new PaySalesOrderCommand(1L, 99L)))
                .isInstanceOf(IllegalStateException.class);

        verify(transaction, never()).pay(anyLong(), anyString(), anyLong());
    }

    @Test
    @DisplayName("订单不存在：不发起预留，抛 404 异常")
    void pay_should_throw_when_order_missing() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new PaySalesOrderCommand(1L, 99L)))
                .isInstanceOf(SalesOrderNotFoundException.class);

        verify(inventoryPort, never()).reserve(any());
        verify(transaction, never()).pay(anyLong(), anyString(), anyLong());
    }

    @Test
    @DisplayName("非待支付状态：预检直接 409，不发起库存预留")
    void pay_should_reject_non_pending_payment_before_reserve() {
        List<SalesOrderItem> items = List.of(
                new SalesOrderItem(1L, "商品A", new BigDecimal("2"), new BigDecimal("10.00")));
        SalesOrderEntity created = SalesOrderEntity.reconstruct(
                1L, "SO20261112000001", 100L, "客户A", 10L, null,
                SalesOrderStatus.CREATED, items, new BigDecimal("20.00"),
                null, null,
                null, null, null, null, null, null,
                null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);

        when(repository.findById(1L)).thenReturn(Optional.of(created));

        assertThatThrownBy(() -> handler.handle(new PaySalesOrderCommand(1L, 99L)))
                .isInstanceOf(SalesOrderStatusException.class);

        verify(inventoryPort, never()).reserve(any());
        verify(transaction, never()).pay(anyLong(), anyString(), anyLong());
    }
}
