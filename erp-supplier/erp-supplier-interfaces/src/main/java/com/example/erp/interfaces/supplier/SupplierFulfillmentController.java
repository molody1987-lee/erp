package com.example.erp.interfaces.supplier;

import com.example.erp.application.supplier.query.GetSupplierFulfillmentQuery;
import com.example.erp.application.supplier.query.GetSupplierFulfillmentQueryHandler;
import com.example.erp.interfaces.common.ApiResponse;
import com.example.erp.interfaces.supplier.response.SupplierFulfillmentResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 供应商履约查询。
 */
@RestController
@RequestMapping("/api/supplier-fulfillments")
@RequiredArgsConstructor
public class SupplierFulfillmentController {

    private final GetSupplierFulfillmentQueryHandler queryHandler;

    @GetMapping("/{orderNo}")
    public ApiResponse<SupplierFulfillmentResponse> get(@PathVariable String orderNo) {
        return ApiResponse.success(
                SupplierFulfillmentResponse.from(
                        queryHandler.handle(new GetSupplierFulfillmentQuery(orderNo))));
    }
}
