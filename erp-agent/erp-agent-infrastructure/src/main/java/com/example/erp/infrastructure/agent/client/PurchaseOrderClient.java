package com.example.erp.infrastructure.agent.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 采购服务客户端：按采购单号查询订单。
 */
@FeignClient(name = "erp-purchase", url = "${erp.purchase.base-url}")
public interface PurchaseOrderClient {

    @GetMapping("/api/purchase-orders/by-no/{orderNo}")
    ApiEnvelope<PurchaseOrderDTO> getByNo(@PathVariable("orderNo") String orderNo);
}
