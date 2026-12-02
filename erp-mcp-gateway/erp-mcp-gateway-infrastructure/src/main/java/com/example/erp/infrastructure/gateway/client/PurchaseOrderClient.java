package com.example.erp.infrastructure.gateway.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "erp-purchase", url = "${erp.purchase.base-url}")
public interface PurchaseOrderClient {

    @GetMapping("/api/purchase-orders/by-no/{orderNo}")
    ApiEnvelope<PurchaseOrderDTO> getByNo(@PathVariable("orderNo") String orderNo);
}
