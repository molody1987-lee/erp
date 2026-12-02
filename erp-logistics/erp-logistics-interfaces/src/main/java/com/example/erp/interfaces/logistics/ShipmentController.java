package com.example.erp.interfaces.logistics;

import com.example.erp.application.logistics.query.GetShipmentQuery;
import com.example.erp.application.logistics.query.GetShipmentQueryHandler;
import com.example.erp.interfaces.common.ApiResponse;
import com.example.erp.interfaces.logistics.response.ShipmentResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 物流轨迹查询。
 */
@RestController
@RequestMapping("/api/shipments")
@RequiredArgsConstructor
public class ShipmentController {

    private final GetShipmentQueryHandler queryHandler;

    @GetMapping("/{orderNo}")
    public ApiResponse<ShipmentResponse> get(@PathVariable String orderNo) {
        return ApiResponse.success(
                ShipmentResponse.from(queryHandler.handle(new GetShipmentQuery(orderNo))));
    }
}
