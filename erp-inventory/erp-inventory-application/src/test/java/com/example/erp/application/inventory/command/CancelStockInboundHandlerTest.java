package com.example.erp.application.inventory.command;

import com.example.erp.domain.inventory.exception.StockInboundNotFoundException;
import com.example.erp.domain.inventory.exception.StockInboundStatusException;
import com.example.erp.domain.inventory.model.StockInboundEntity;
import com.example.erp.domain.inventory.model.StockInboundItem;
import com.example.erp.domain.inventory.model.StockInboundStatus;
import com.example.erp.domain.inventory.repository.StockInboundRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 取消入库 Handler 测试。
 * 覆盖 tasks.md T-5 的 AC-6/AC-7。
 */
@ExtendWith(MockitoExtension.class)
class CancelStockInboundHandlerTest {

    @Mock
    private StockInboundRepository inboundRepository;

    @InjectMocks
    private CancelStockInboundHandler handler;

    private StockInboundEntity draft() {
        return StockInboundEntity.reconstruct(
                1L, "SI001", 1001L, "供应商A",
                1L, StockInboundStatus.DRAFT,
                List.of(new StockInboundItem(2001L, "螺丝", new BigDecimal("5.0000"), new BigDecimal("2.50"))),
                new BigDecimal("12.50"),
                null, null, null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);
    }

    @Test
    void 草稿可以取消并保存() {
        when(inboundRepository.findById(1L)).thenReturn(Optional.of(draft()));

        handler.handle(new CancelStockInboundCommand(1L, 9001L));

        ArgumentCaptor<StockInboundEntity> captor = ArgumentCaptor.forClass(StockInboundEntity.class);
        verify(inboundRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(StockInboundStatus.CANCELLED);
        assertThat(captor.getValue().getCancelledBy()).isEqualTo(9001L);
    }

    @Test
    void 已确认单据不能取消() {
        StockInboundEntity confirmed = StockInboundEntity.reconstruct(
                1L, "SI001", 1001L, "供应商A",
                1L, StockInboundStatus.CONFIRMED,
                List.of(new StockInboundItem(2001L, "螺丝", new BigDecimal("5.0000"), new BigDecimal("2.50"))),
                new BigDecimal("12.50"),
                9000L, LocalDateTime.now(), null, null,
                LocalDateTime.now(), LocalDateTime.now(), 1);

        when(inboundRepository.findById(1L)).thenReturn(Optional.of(confirmed));

        assertThatThrownBy(() -> handler.handle(new CancelStockInboundCommand(1L, 9001L)))
                .isInstanceOf(StockInboundStatusException.class);
    }

    @Test
    void 不存在的单据应抛异常() {
        when(inboundRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> handler.handle(new CancelStockInboundCommand(999L, 9001L)))
                .isInstanceOf(StockInboundNotFoundException.class);
    }
}
