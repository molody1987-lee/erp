package com.example.erp.application.inventory.command;

import com.example.erp.application.inventory.FlowNoGenerator;
import com.example.erp.domain.inventory.exception.StockInboundNotFoundException;
import com.example.erp.domain.inventory.exception.StockInboundStatusException;
import com.example.erp.domain.inventory.model.StockBalanceEntity;
import com.example.erp.domain.inventory.model.StockInboundEntity;
import com.example.erp.domain.inventory.model.StockInboundItem;
import com.example.erp.domain.inventory.model.StockInboundStatus;
import com.example.erp.domain.inventory.repository.StockBalanceRepository;
import com.example.erp.domain.inventory.repository.StockFlowRepository;
import com.example.erp.domain.inventory.repository.StockInboundRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 确认入库 Handler 测试（核心）。
 *
 * 覆盖 tasks.md T-4 的 AC-3/AC-4/AC-5：
 * - AC-3：草稿确认后余额累加
 * - AC-4：已确认单据再次确认返回 409（领域异常），余额不变
 * - AC-5：同一商品多行明细合并数量后累加
 */
@ExtendWith(MockitoExtension.class)
class ConfirmStockInboundHandlerTest {

    @Mock
    private StockInboundRepository inboundRepository;

    @Mock
    private StockBalanceRepository balanceRepository;

    @Mock
    private StockFlowRepository flowRepository;

    @Mock
    private FlowNoGenerator flowNoGenerator;

    @InjectMocks
    private ConfirmStockInboundHandler handler;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(flowNoGenerator.next()).thenReturn("SF202611100000001");
    }

    @Test
    void 草稿确认后应累加余额并改状态() {
        StockInboundEntity draft = StockInboundEntity.reconstruct(
                1L, "SI001", 1001L, "供应商A",
                1L, StockInboundStatus.DRAFT,
                List.of(new StockInboundItem(2001L, "螺丝", new BigDecimal("5.0000"), new BigDecimal("2.50"))),
                new BigDecimal("12.50"),
                null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);

        StockBalanceEntity existingBalance = StockBalanceEntity.createIfAbsent(1L, 2001L);
        existingBalance.increase(new BigDecimal("10.0000"));

        when(inboundRepository.findById(1L)).thenReturn(Optional.of(draft));
        when(balanceRepository.findByWarehouseAndProduct(1L, 2001L)).thenReturn(Optional.of(existingBalance));
        when(balanceRepository.save(any(StockBalanceEntity.class))).thenReturn(100L);

        handler.handle(new ConfirmStockInboundCommand(1L, 9001L));

        // 余额应为 10 + 5 = 15
        ArgumentCaptor<StockBalanceEntity> balanceCaptor = ArgumentCaptor.forClass(StockBalanceEntity.class);
        verify(balanceRepository).save(balanceCaptor.capture());
        assertThat(balanceCaptor.getValue().getQuantity()).isEqualByComparingTo(new BigDecimal("15.0000"));

        // 入库单状态应为 CONFIRMED
        ArgumentCaptor<StockInboundEntity> inboundCaptor = ArgumentCaptor.forClass(StockInboundEntity.class);
        verify(inboundRepository).save(inboundCaptor.capture());
        assertThat(inboundCaptor.getValue().getStatus()).isEqualTo(StockInboundStatus.CONFIRMED);
    }

    @Test
    void 已确认单据不能重复确认() {
        StockInboundEntity confirmed = StockInboundEntity.reconstruct(
                1L, "SI001", 1001L, "供应商A",
                1L, StockInboundStatus.CONFIRMED,
                List.of(new StockInboundItem(2001L, "螺丝", new BigDecimal("5.0000"), new BigDecimal("2.50"))),
                new BigDecimal("12.50"),
                9000L, LocalDateTime.now(), null, null,
                LocalDateTime.now(), LocalDateTime.now(), 1);

        when(inboundRepository.findById(1L)).thenReturn(Optional.of(confirmed));

        assertThatThrownBy(() -> handler.handle(new ConfirmStockInboundCommand(1L, 9001L)))
                .isInstanceOf(StockInboundStatusException.class);

        // 余额仓储不应被调用，确认了不会重复累加
        verify(balanceRepository, never()).save(any());
    }

    @Test
    void 单据不存在应抛异常() {
        when(inboundRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new ConfirmStockInboundCommand(999L, 9001L)))
                .isInstanceOf(StockInboundNotFoundException.class);
    }

    @Test
    void 新商品确认时应自动初始化余额() {
        StockInboundEntity draft = StockInboundEntity.reconstruct(
                1L, "SI001", 1001L, "供应商A",
                1L, StockInboundStatus.DRAFT,
                List.of(new StockInboundItem(9999L, "新商品", new BigDecimal("3.0000"), new BigDecimal("1.00"))),
                new BigDecimal("3.00"),
                null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);

        when(inboundRepository.findById(1L)).thenReturn(Optional.of(draft));
        // 余额不存在，返回 empty
        when(balanceRepository.findByWarehouseAndProduct(1L, 9999L)).thenReturn(Optional.empty());
        when(balanceRepository.save(any(StockBalanceEntity.class))).thenReturn(200L);

        handler.handle(new ConfirmStockInboundCommand(1L, 9001L));

        ArgumentCaptor<StockBalanceEntity> captor = ArgumentCaptor.forClass(StockBalanceEntity.class);
        verify(balanceRepository).save(captor.capture());
        // 新商品余额应为 0 + 3 = 3
        assertThat(captor.getValue().getQuantity()).isEqualByComparingTo(new BigDecimal("3.0000"));
    }

    @Test
    void 同一商品多行明细应合并后累加() {
        StockInboundEntity draft = StockInboundEntity.reconstruct(
                1L, "SI001", 1001L, "供应商A",
                1L, StockInboundStatus.DRAFT,
                List.of(
                        new StockInboundItem(2001L, "螺丝A", new BigDecimal("2.0000"), new BigDecimal("1.00")),
                        new StockInboundItem(2001L, "螺丝B", new BigDecimal("3.0000"), new BigDecimal("1.00"))
                ),
                new BigDecimal("5.00"),
                null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);

        when(inboundRepository.findById(1L)).thenReturn(Optional.of(draft));
        when(balanceRepository.findByWarehouseAndProduct(1L, 2001L)).thenReturn(Optional.empty());
        when(balanceRepository.save(any(StockBalanceEntity.class))).thenReturn(300L);

        handler.handle(new ConfirmStockInboundCommand(1L, 9001L));

        ArgumentCaptor<StockBalanceEntity> captor = ArgumentCaptor.forClass(StockBalanceEntity.class);
        verify(balanceRepository).save(captor.capture());
        // 2 + 3 = 5
        assertThat(captor.getValue().getQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
    }
}
