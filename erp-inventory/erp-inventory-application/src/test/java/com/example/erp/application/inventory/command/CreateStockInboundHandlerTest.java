package com.example.erp.application.inventory.command;

import com.example.erp.application.inventory.InboundNoGenerator;
import com.example.erp.application.inventory.result.CreateStockInboundResult;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 创建入库单 Handler 测试。
 * Mock Repository 和单号生成器，验证聚合构造和保存调用。
 */
@ExtendWith(MockitoExtension.class)
class CreateStockInboundHandlerTest {

    @Mock
    private StockInboundRepository inboundRepository;

    @Mock
    private InboundNoGenerator inboundNoGenerator;

    @InjectMocks
    private CreateStockInboundHandler handler;

    @Test
    void 创建入库单应返回ID和单号并保存() {
        when(inboundNoGenerator.next()).thenReturn("SI20261110000001");
        when(inboundRepository.save(org.mockito.ArgumentMatchers.any(StockInboundEntity.class)))
                .thenReturn(1L);

        var itemCmd = new StockInboundItemCommand(
                2001L, "螺丝", new BigDecimal("5.0000"), new BigDecimal("2.50"));
        CreateStockInboundCommand command = new CreateStockInboundCommand(
                1001L, "示例供应商", 1L, List.of(itemCmd));

        CreateStockInboundResult result = handler.handle(command);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.orderNo()).isEqualTo("SI20261110000001");

        ArgumentCaptor<StockInboundEntity> captor = ArgumentCaptor.forClass(StockInboundEntity.class);
        verify(inboundRepository).save(captor.capture());
        StockInboundEntity entity = captor.getValue();
        assertThat(entity.getStatus()).isEqualTo(StockInboundStatus.DRAFT);
        assertThat(entity.getItems()).hasSize(1);
    }
}
