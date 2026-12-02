package com.example.erp.infrastructure.inventory.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * OpenFeign 客户端：调 erp-inventory 服务的锁定/释放端点。
 *
 * 使用硬编码 URL（${inventory.base-url}），无需服务发现。
 * 如果 inventory 服务不可用或库存不足，Feign 会抛 FeignException，
 * 由上层 Handler 捕获后转换为友好错误给用户。
 */
@FeignClient(
        name = "inventory-service",
        url = "${inventory.base-url}",
        configuration = FeignConfig.class
)
public interface InventoryFeignClient {

    /**
     * 创建库存锁定（销售订单确认时调用）。
     */
    @PostMapping("/api/reservations")
    FeignApiResponse<CreateReservationResultDTO> reserve(@RequestBody CreateReservationDTO request);

    /**
     * 释放库存锁定（销售订单取消时调用）。
     */
    @PostMapping("/api/reservations/{reservationNo}/release")
    FeignApiResponse<Void> release(@PathVariable String reservationNo,
                                   @RequestBody ReleaseReservationDTO request);
}
