package com.example.erp.infrastructure.agent.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 供应商服务客户端：按订单号查询履约状态。
 */
@FeignClient(name = "erp-supplier", url = "${erp.supplier.base-url}")
public interface SupplierClient {

    @GetMapping("/api/supplier-fulfillments/{orderNo}")
    ApiEnvelope<SupplierFulfillmentDTO> get(@PathVariable("orderNo") String orderNo);
}
