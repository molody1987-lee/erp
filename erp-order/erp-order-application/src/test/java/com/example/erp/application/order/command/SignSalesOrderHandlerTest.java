package com.example.erp.application.order.command;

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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 签收 Handler 测试。
 */
@ExtendWith(MockitoExtension.class)
class SignSalesOrderHandlerTest {

    @Mock
    private SalesOrderRepository repository;

    @InjectMocks
    private SignSalesOrderHandler handler;

    private static SalesOrderEntity orderWithStatus(SalesOrderStatus status) {
        List<SalesOrderItem> items = List.of(
                new SalesOrderItem(1L, "商品A", new BigDecimal("2"), new BigDecimal("10.00")));
        return SalesOrderEntity.reconstruct(
                1L, "SO20261112000001", 100L, "客户A", 10L, null, status,
                items, new BigDecimal("20.00"),
                null, null,
                null, null, null, null, null, null,
                null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);
    }

    @Test
    @DisplayName("已发货订单签收成功并保存")
    void sign_should_save_shipped_order_as_signed() {
        when(repository.findById(1L)).thenReturn(Optional.of(orderWithStatus(SalesOrderStatus.SHIPPED)));

        handler.handle(new SignSalesOrderCommand(1L, 99L));

        verify(repository).save(any(SalesOrderEntity.class));
    }

    @Test
    @DisplayName("已支付订单签收被状态守卫拒绝，不保存")
    void sign_should_reject_paid_order() {
        when(repository.findById(1L)).thenReturn(Optional.of(orderWithStatus(SalesOrderStatus.PAID)));

        assertThatThrownBy(() -> handler.handle(new SignSalesOrderCommand(1L, 99L)))
                .isInstanceOf(SalesOrderStatusException.class);

        verify(repository, never()).save(any(SalesOrderEntity.class));
    }

    @Test
    @DisplayName("订单不存在抛 404 异常")
    void sign_should_throw_when_order_missing() {
        when(repository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new SignSalesOrderCommand(1L, 99L)))
                .isInstanceOf(SalesOrderNotFoundException.class);
    }
}
