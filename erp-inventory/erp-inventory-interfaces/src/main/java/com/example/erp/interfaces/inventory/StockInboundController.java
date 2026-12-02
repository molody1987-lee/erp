package com.example.erp.interfaces.inventory;

import com.example.erp.application.inventory.command.CancelStockInboundCommand;
import com.example.erp.application.inventory.command.CancelStockInboundHandler;
import com.example.erp.application.inventory.command.ConfirmStockInboundCommand;
import com.example.erp.application.inventory.command.ConfirmStockInboundHandler;
import com.example.erp.application.inventory.command.CreateStockInboundCommand;
import com.example.erp.application.inventory.command.CreateStockInboundHandler;
import com.example.erp.application.inventory.command.StockInboundItemCommand;
import com.example.erp.application.inventory.query.GetStockInboundQuery;
import com.example.erp.application.inventory.query.GetStockInboundQueryHandler;
import com.example.erp.application.inventory.query.PageResult;
import com.example.erp.application.inventory.query.PageStockInboundQuery;
import com.example.erp.application.inventory.query.PageStockInboundQueryHandler;
import com.example.erp.application.inventory.query.StockInboundListItemView;
import com.example.erp.application.inventory.query.StockInboundView;
import com.example.erp.interfaces.common.ApiResponse;
import com.example.erp.interfaces.inventory.request.CancelStockInboundRequest;
import com.example.erp.interfaces.inventory.request.ConfirmStockInboundRequest;
import com.example.erp.interfaces.inventory.request.CreateStockInboundRequest;
import com.example.erp.interfaces.inventory.request.StockInboundItemRequest;
import com.example.erp.interfaces.inventory.response.CreateStockInboundResponse;
import com.example.erp.interfaces.inventory.response.StockInboundResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 入库单 Controller。
 * 只做协议转换（Request → Command/Query、View → Response）和调用 Handler。
 * 禁止写业务逻辑，禁止注入 Mapper/Repository。
 */
@RestController
@RequestMapping("/api/stock-inbounds")
@RequiredArgsConstructor
public class StockInboundController {

    private final CreateStockInboundHandler createHandler;
    private final ConfirmStockInboundHandler confirmHandler;
    private final CancelStockInboundHandler cancelHandler;
    private final GetStockInboundQueryHandler getHandler;
    private final PageStockInboundQueryHandler pageHandler;

    @PostMapping
    public ResponseEntity<ApiResponse<CreateStockInboundResponse>> create(@RequestBody CreateStockInboundRequest req) {
        List<StockInboundItemCommand> itemCommands = req.items().stream()
                .map(r -> new StockInboundItemCommand(r.productId(), r.productName(), r.quantity(), r.unitPrice()))
                .toList();

        CreateStockInboundCommand command = new CreateStockInboundCommand(
                req.supplierId(), req.supplierName(), req.warehouseId(), itemCommands);

        var result = createHandler.handle(command);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(CreateStockInboundResponse.from(result.id(), result.orderNo())));
    }

    @PostMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<Void>> confirm(@PathVariable Long id,
                                                     @RequestBody ConfirmStockInboundRequest req) {
        confirmHandler.handle(new ConfirmStockInboundCommand(id, req.operatorId()));
        return ResponseEntity.ok(ApiResponse.success());
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(@PathVariable Long id,
                                                     @RequestBody CancelStockInboundRequest req) {
        cancelHandler.handle(new CancelStockInboundCommand(id, req.operatorId()));
        return ResponseEntity.ok(ApiResponse.success());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<StockInboundResponse>> get(@PathVariable Long id) {
        StockInboundView view = getHandler.handle(new GetStockInboundQuery(id));
        return ResponseEntity.ok(ApiResponse.success(StockInboundResponse.from(view)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResult<StockInboundListItemView>>> page(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) java.time.LocalDateTime from,
            @RequestParam(required = false) java.time.LocalDateTime to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageStockInboundQuery query = new PageStockInboundQuery(warehouseId, status, from, to, page, size);
        return ResponseEntity.ok(ApiResponse.success(pageHandler.handle(query)));
    }
}
