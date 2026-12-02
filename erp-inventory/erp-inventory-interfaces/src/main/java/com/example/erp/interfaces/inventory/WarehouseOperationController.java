package com.example.erp.interfaces.inventory;

import com.example.erp.application.inventory.query.GetWarehouseOperationQuery;
import com.example.erp.application.inventory.query.GetWarehouseOperationQueryHandler;
import com.example.erp.interfaces.common.ApiResponse;
import com.example.erp.interfaces.inventory.response.WarehouseOperationResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仓库作业查询（按来源采购单号），供到货诊断使用。
 */
@RestController
@RequestMapping("/api/warehouse-operations")
@RequiredArgsConstructor
public class WarehouseOperationController {

    private final GetWarehouseOperationQueryHandler queryHandler;

    @GetMapping("/{orderNo}")
    public ApiResponse<WarehouseOperationResponse> get(@PathVariable String orderNo) {
        return ApiResponse.success(WarehouseOperationResponse.from(
                queryHandler.handle(new GetWarehouseOperationQuery(orderNo))));
    }
}
