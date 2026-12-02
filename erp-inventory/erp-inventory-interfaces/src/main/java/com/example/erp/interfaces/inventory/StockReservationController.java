package com.example.erp.interfaces.inventory;

import com.example.erp.application.inventory.command.CreateReservationHandler;
import com.example.erp.application.inventory.command.ReleaseReservationCommand;
import com.example.erp.application.inventory.command.ReleaseReservationHandler;
import com.example.erp.application.inventory.command.ReserveInventoryCommand;
import com.example.erp.application.inventory.command.ReserveInventoryCommand.ReserveItemCommand;
import com.example.erp.interfaces.common.ApiResponse;
import com.example.erp.interfaces.inventory.request.CreateReservationRequest;
import com.example.erp.interfaces.inventory.request.ReleaseReservationRequest;
import com.example.erp.interfaces.inventory.response.CreateReservationResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 单据锁定 Controller（给 erp-order 通过 OpenFeign 调用）。
 */
@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class StockReservationController {

    private final CreateReservationHandler createHandler;
    private final ReleaseReservationHandler releaseHandler;

    /**
     * 创建锁定（销售订单确认时调用）。返回 reservationNo。
     */
    @PostMapping
    public ResponseEntity<ApiResponse<CreateReservationResponse>> create(
            @RequestBody CreateReservationRequest req) {
        List<ReserveItemCommand> itemCommands = req.items().stream()
                .map(r -> new ReserveItemCommand(r.productId(), r.productName(), r.quantity()))
                .toList();

        ReserveInventoryCommand command = new ReserveInventoryCommand(
                req.sourceType(), req.sourceId(), req.sourceNo(),
                req.warehouseId(), req.operatorId(), itemCommands);

        var result = createHandler.handle(command);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(CreateReservationResponse.from(result)));
    }

    /**
     * 释放锁定（销售订单取消时调用，或定时任务超时释放）。
     */
    @PostMapping("/{reservationNo}/release")
    public ResponseEntity<ApiResponse<Void>> release(
            @PathVariable String reservationNo,
            @RequestBody ReleaseReservationRequest req) {
        releaseHandler.handle(new ReleaseReservationCommand(reservationNo, req.operatorId(), req.reason()));
        return ResponseEntity.ok(ApiResponse.success());
    }
}
