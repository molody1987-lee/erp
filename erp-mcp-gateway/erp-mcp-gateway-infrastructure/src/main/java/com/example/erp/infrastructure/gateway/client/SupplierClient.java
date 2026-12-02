package com.example.erp.infrastructure.gateway.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "erp-supplier", url = "${erp.supplier.base-url}")
public interface SupplierClient {

    @GetMapping("/api/supplier-fulfillments/{orderNo}")
    ApiEnvelope<SupplierFulfillmentDTO> get(@PathVariable("orderNo") String orderNo);
}
