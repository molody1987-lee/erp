package com.example.erp.infrastructure.inventory.client;

import com.example.erp.application.order.port.InventoryPort;
import feign.FeignException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InventoryFeignAdapter} 单元测试。
 *
 * 重点覆盖 release 的「失败不阻断」契约：Feign 调用失败时适配器吞掉异常仅记日志，
 * 保证「取消已支付订单且库存释放失败」场景（openspec spec）的 THEN 成立——
 * 订单照常 CANCELLED，库存预留由库存侧超时释放兜底。
 */
@ExtendWith(MockitoExtension.class)
class InventoryFeignAdapterTest {

    @Mock
    private InventoryFeignClient client;

    @InjectMocks
    private InventoryFeignAdapter adapter;

    private final InventoryPort.ReleaseRequest request =
            new InventoryPort.ReleaseRequest(99L, "ORDER_CANCEL");

    @Test
    @DisplayName("释放失败不阻断：Feign 抛异常被吞掉，仅记录日志")
    void release_should_swallow_feign_exception() {
        when(client.release(anyString(), any(ReleaseReservationDTO.class)))
                .thenThrow(mock(FeignException.class));

        assertThatCode(() -> adapter.release("RES-001", request))
                .doesNotThrowAnyException();

        verify(client).release(eq("RES-001"), any(ReleaseReservationDTO.class));
    }

    @Test
    @DisplayName("释放失败不阻断：业务响应 code 非 0 不抛异常")
    void release_should_not_throw_when_response_not_success() {
        when(client.release(anyString(), any(ReleaseReservationDTO.class)))
                .thenReturn(new FeignApiResponse<>(50001, "库存服务内部错误", null));

        assertThatCode(() -> adapter.release("RES-001", request))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("释放失败不阻断：响应为 null 不抛异常")
    void release_should_not_throw_when_response_null() {
        when(client.release(anyString(), any(ReleaseReservationDTO.class)))
                .thenReturn(null);

        assertThatCode(() -> adapter.release("RES-001", request))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("释放成功：透传预留单号与操作人/原因")
    void release_should_pass_through_reservation_no_and_request() {
        when(client.release(anyString(), any(ReleaseReservationDTO.class)))
                .thenReturn(new FeignApiResponse<>(0, "OK", null));

        adapter.release("RES-002", request);

        verify(client).release("RES-002", new ReleaseReservationDTO(99L, "ORDER_CANCEL"));
        verify(client, never()).reserve(any());
    }
}
