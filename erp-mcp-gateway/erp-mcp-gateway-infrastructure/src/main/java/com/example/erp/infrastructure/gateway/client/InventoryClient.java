package com.example.erp.infrastructure.gateway.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "erp-inventory", url = "${erp.inventory.base-url}")
public interface InventoryClient {

    @GetMapping("/api/warehouse-operations/{orderNo}")
    ApiEnvelope<WarehouseOperationDTO> get(@PathVariable("orderNo") String orderNo);
}
