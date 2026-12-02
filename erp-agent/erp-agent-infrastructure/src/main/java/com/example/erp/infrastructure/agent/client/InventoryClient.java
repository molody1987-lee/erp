package com.example.erp.infrastructure.agent.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 库存服务客户端：按来源采购单号查询仓库作业状态。
 */
@FeignClient(name = "erp-inventory", url = "${erp.inventory.base-url}")
public interface InventoryClient {

    @GetMapping("/api/warehouse-operations/{orderNo}")
    ApiEnvelope<WarehouseOperationDTO> get(@PathVariable("orderNo") String orderNo);
}
