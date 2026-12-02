package com.example.erp.infrastructure.inventory.client;

import com.example.erp.application.order.exception.InventoryOperationException;
import com.example.erp.application.order.port.InventoryPort;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * {@link InventoryPort} 的 OpenFeign 实现。
 *
 * 负责把 FeignException 转换为应用层异常，并屏蔽库存服务的接口细节。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryFeignAdapter implements InventoryPort {

    private final InventoryFeignClient inventoryClient;

    @Override
    public String reserve(ReservationRequest request) {
        List<CreateReservationDTO.ReservationItemDTO> items = request.items().stream()
                .map(i -> new CreateReservationDTO.ReservationItemDTO(
                        i.productId(), i.productName(), i.quantity()))
                .toList();

        CreateReservationDTO dto = new CreateReservationDTO(
                request.sourceType(),
                request.sourceId(),
                request.sourceNo(),
                request.warehouseId(),
                request.operatorId(),
                items);

        try {
            FeignApiResponse<CreateReservationResultDTO> response = inventoryClient.reserve(dto);

            if (response == null || !response.isSuccess() || response.data() == null) {
                log.warn("库存锁定失败：code={}, message={}",
                        response != null ? response.code() : "null",
                        response != null ? response.message() : "Feign 无响应");
                throw new InventoryOperationException(
                        "库存锁定失败：" + (response != null ? response.message() : "服务无响应"));
            }
            return response.data().reservationNo();
        } catch (FeignException e) {
            log.warn("调用库存服务失败，HTTP {}：{}", e.status(), e.contentUTF8());
            String message = switch (e.status()) {
                case 409 -> "可用库存不足，无法确认销售订单";
                case 404 -> "库存服务不可用（锁定接口不存在）";
                case 500 -> "库存服务内部错误，请稍后重试";
                default -> "库存服务调用失败（HTTP " + e.status() + "）";
            };
            throw new InventoryOperationException(message, e);
        }
    }

    @Override
    public void release(String reservationNo, ReleaseRequest request) {
        try {
            FeignApiResponse<Void> response = inventoryClient.release(
                    reservationNo,
                    new ReleaseReservationDTO(request.operatorId(), request.reason()));

            if (response == null || !response.isSuccess()) {
                log.warn("库存释放返回异常：reservationNo={}, code={}",
                        reservationNo,
                        response != null ? response.code() : "null");
            }
        } catch (FeignException e) {
            // 释放失败不回滚订单取消——有定时任务超时释放兜底
            log.warn("释放库存锁定失败（不阻断订单取消）：reservationNo={}, HTTP {}: {}",
                    reservationNo, e.status(), e.contentUTF8());
        }
    }
}
