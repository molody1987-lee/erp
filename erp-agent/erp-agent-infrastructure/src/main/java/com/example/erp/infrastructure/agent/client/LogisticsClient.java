package com.example.erp.infrastructure.agent.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 物流服务客户端：按订单号查询物流轨迹。
 */
@FeignClient(name = "erp-logistics", url = "${erp.logistics.base-url}")
public interface LogisticsClient {

    @GetMapping("/api/shipments/{orderNo}")
    ApiEnvelope<ShipmentDTO> get(@PathVariable("orderNo") String orderNo);
}
