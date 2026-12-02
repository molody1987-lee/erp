package com.example.erp.application.inventory.command;

import com.example.erp.application.inventory.FlowNoGenerator;
import com.example.erp.domain.inventory.exception.StockTransferNotFoundException;
import com.example.erp.domain.inventory.exception.StockTransferStatusException;
import com.example.erp.domain.inventory.model.StockBalanceEntity;
import com.example.erp.domain.inventory.model.StockTransferEntity;
import com.example.erp.domain.inventory.model.StockTransferItem;
import com.example.erp.domain.inventory.model.StockTransferStatus;
import com.example.erp.domain.inventory.repository.StockBalanceRepository;
import com.example.erp.domain.inventory.repository.StockFlowRepository;
import com.example.erp.domain.inventory.repository.StockTransferRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 确认调拨 Handler 测试（核心）。
 *
 * 覆盖 tasks.md T-4：
 * - 草稿确认后源仓扣减、目标仓增加
 * - 已确认单据再次确认返回异常，余额不变
 * - 源仓余额不足时抛 InsufficientStockException
 * - 同一商品多行明细合并后处理
 */
@ExtendWith(MockitoExtension.class)
class ConfirmStockTransferHandlerTest {

    @Mock
    private StockTransferRepository transferRepository;

    @Mock
    private StockBalanceRepository balanceRepository;

    @Mock
    private StockFlowRepository flowRepository;

    @Mock
    private FlowNoGenerator flowNoGenerator;

    @InjectMocks
    private ConfirmStockTransferHandler handler;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(flowNoGenerator.next()).thenReturn("SF202611100000001");
    }

    private StockTransferEntity transferDraft(StockTransferItem... items) {
        return StockTransferEntity.reconstruct(
                1L, "ST001",
                1L, 2L,
                StockTransferStatus.DRAFT,
                List.of(items), new BigDecimal("5.0000"),
                null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);
    }

    @Test
    void 草稿确认后应源仓扣减目标仓增加() {
        StockTransferEntity draft = transferDraft(
                new StockTransferItem(2001L, "螺丝", new BigDecimal("5.0000")));

        StockBalanceEntity sourceBalance = StockBalanceEntity.createIfAbsent(1L, 2001L);
        sourceBalance.increase(new BigDecimal("10.0000"));

        when(transferRepository.findById(1L)).thenReturn(Optional.of(draft));
        // 源仓返回现有余额，目标仓返回 empty（需初始化）
        when(balanceRepository.findByWarehouseAndProduct(1L, 2001L)).thenReturn(Optional.of(sourceBalance));
        when(balanceRepository.findByWarehouseAndProduct(2L, 2001L)).thenReturn(Optional.empty());
        when(balanceRepository.save(any(StockBalanceEntity.class))).thenReturn(100L);

        handler.handle(new ConfirmStockTransferCommand(1L, 9001L));

        // 验证余额更新了两次：一次源仓扣减、一次目标仓增加
        ArgumentCaptor<StockBalanceEntity> captor = ArgumentCaptor.forClass(StockBalanceEntity.class);
        verify(balanceRepository, org.mockito.Mockito.times(2)).save(captor.capture());

        List<StockBalanceEntity> saved = captor.getAllValues();
        // 源仓：10 - 5 = 5
        StockBalanceEntity sourceSaved = saved.stream().filter(b -> b.getWarehouseId().equals(1L)).findFirst().get();
        assertThat(sourceSaved.getQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
        // 目标仓：0 + 5 = 5
        StockBalanceEntity targetSaved = saved.stream().filter(b -> b.getWarehouseId().equals(2L)).findFirst().get();
        assertThat(targetSaved.getQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
    }

    @Test
    void 已确认单据不能重复确认() {
        StockTransferEntity confirmed = StockTransferEntity.reconstruct(
                1L, "ST001", 1L, 2L,
                StockTransferStatus.CONFIRMED,
                List.of(new StockTransferItem(2001L, "螺丝", new BigDecimal("5.0000"))),
                new BigDecimal("5.0000"),
                9000L, LocalDateTime.now(), null, null,
                LocalDateTime.now(), LocalDateTime.now(), 1);

        when(transferRepository.findById(1L)).thenReturn(Optional.of(confirmed));

        assertThatThrownBy(() -> handler.handle(new ConfirmStockTransferCommand(1L, 9001L)))
                .isInstanceOf(StockTransferStatusException.class);
    }

    @Test
    void 源仓余额不足应抛异常() {
        StockTransferEntity draft = transferDraft(
                new StockTransferItem(2001L, "螺丝", new BigDecimal("5.0000")));

        StockBalanceEntity lowBalance = StockBalanceEntity.createIfAbsent(1L, 2001L);
        lowBalance.increase(new BigDecimal("2.0000"));  // 只有 2，要扣 5

        when(transferRepository.findById(1L)).thenReturn(Optional.of(draft));
        when(balanceRepository.findByWarehouseAndProduct(1L, 2001L)).thenReturn(Optional.of(lowBalance));

        assertThatThrownBy(() -> handler.handle(new ConfirmStockTransferCommand(1L, 9001L)))
                .isInstanceOf(StockBalanceEntity.InsufficientStockException.class);
    }

    @Test
    void 不存在的单据应抛异常() {
        when(transferRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new ConfirmStockTransferCommand(999L, 9001L)))
                .isInstanceOf(StockTransferNotFoundException.class);
    }

    @Test
    void 同一商品多行明细应合并后处理() {
        StockTransferEntity draft = transferDraft(
                new StockTransferItem(2001L, "螺丝A", new BigDecimal("2.0000")),
                new StockTransferItem(2001L, "螺丝B", new BigDecimal("3.0000")));

        StockBalanceEntity sourceBalance = StockBalanceEntity.createIfAbsent(1L, 2001L);
        sourceBalance.increase(new BigDecimal("10.0000"));

        when(transferRepository.findById(1L)).thenReturn(Optional.of(draft));
        when(balanceRepository.findByWarehouseAndProduct(1L, 2001L)).thenReturn(Optional.of(sourceBalance));
        when(balanceRepository.findByWarehouseAndProduct(2L, 2001L)).thenReturn(Optional.empty());
        when(balanceRepository.save(any(StockBalanceEntity.class))).thenReturn(300L);

        handler.handle(new ConfirmStockTransferCommand(1L, 9001L));

        // 2 + 3 = 5，源仓 10 - 5 = 5，目标仓 0 + 5 = 5
        ArgumentCaptor<StockBalanceEntity> captor = ArgumentCaptor.forClass(StockBalanceEntity.class);
        verify(balanceRepository, org.mockito.Mockito.times(2)).save(captor.capture());

        List<StockBalanceEntity> saved = captor.getAllValues();
        StockBalanceEntity sourceSaved = saved.stream().filter(b -> b.getWarehouseId().equals(1L)).findFirst().get();
        StockBalanceEntity targetSaved = saved.stream().filter(b -> b.getWarehouseId().equals(2L)).findFirst().get();
        assertThat(sourceSaved.getQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
        assertThat(targetSaved.getQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
    }
}
