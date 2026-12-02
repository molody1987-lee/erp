package com.example.erp.infrastructure.gateway.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "erp-logistics", url = "${erp.logistics.base-url}")
public interface LogisticsClient {

    @GetMapping("/api/shipments/{orderNo}")
    ApiEnvelope<ShipmentDTO> get(@PathVariable("orderNo") String orderNo);
}
