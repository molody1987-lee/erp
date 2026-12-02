package com.example.erp.interfaces.inventory;

import com.example.erp.application.inventory.command.CancelStockTransferCommand;
import com.example.erp.application.inventory.command.CancelStockTransferHandler;
import com.example.erp.application.inventory.command.ConfirmStockTransferCommand;
import com.example.erp.application.inventory.command.ConfirmStockTransferHandler;
import com.example.erp.application.inventory.command.CreateStockTransferCommand;
import com.example.erp.application.inventory.command.CreateStockTransferHandler;
import com.example.erp.application.inventory.command.StockTransferItemCommand;
import com.example.erp.application.inventory.query.GetStockTransferQuery;
import com.example.erp.application.inventory.query.GetStockTransferQueryHandler;
import com.example.erp.application.inventory.query.PageResult;
import com.example.erp.application.inventory.query.PageStockTransferQuery;
import com.example.erp.application.inventory.query.PageStockTransferQueryHandler;
import com.example.erp.application.inventory.query.StockTransferListItemView;
import com.example.erp.application.inventory.query.StockTransferView;
import com.example.erp.interfaces.common.ApiResponse;
import com.example.erp.interfaces.inventory.request.CancelStockTransferRequest;
import com.example.erp.interfaces.inventory.request.ConfirmStockTransferRequest;
import com.example.erp.interfaces.inventory.request.CreateStockTransferRequest;
import com.example.erp.interfaces.inventory.response.CreateStockTransferResponse;
import com.example.erp.interfaces.inventory.response.StockTransferResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 调拨单 Controller。
 * 只做协议转换，禁止写业务逻辑。
 */
@RestController
@RequestMapping("/api/stock-transfers")
@RequiredArgsConstructor
public class StockTransferController {

    private final CreateStockTransferHandler createHandler;
    private final ConfirmStockTransferHandler confirmHandler;
    private final CancelStockTransferHandler cancelHandler;
    private final GetStockTransferQueryHandler getHandler;
    private final PageStockTransferQueryHandler pageHandler;

    @PostMapping
    public ResponseEntity<ApiResponse<CreateStockTransferResponse>> create(
            @RequestBody CreateStockTransferRequest req) {
        List<StockTransferItemCommand> itemCommands = req.items().stream()
                .map(r -> new StockTransferItemCommand(r.productId(), r.productName(), r.quantity()))
                .toList();

        CreateStockTransferCommand command = new CreateStockTransferCommand(
                req.sourceWarehouseId(), req.targetWarehouseId(), itemCommands);

        var result = createHandler.handle(command);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(CreateStockTransferResponse.from(result.id(), result.transferNo())));
    }

    @PostMapping("/{id}/confirm")
    public ResponseEntity<ApiResponse<Void>> confirm(@PathVariable Long id,
                                                     @RequestBody ConfirmStockTransferRequest req) {
        confirmHandler.handle(new ConfirmStockTransferCommand(id, req.operatorId()));
        return ResponseEntity.ok(ApiResponse.success());
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancel(@PathVariable Long id,
                                                     @RequestBody CancelStockTransferRequest req) {
        cancelHandler.handle(new CancelStockTransferCommand(id, req.operatorId()));
        return ResponseEntity.ok(ApiResponse.success());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<StockTransferResponse>> get(@PathVariable Long id) {
        StockTransferView view = getHandler.handle(new GetStockTransferQuery(id));
        return ResponseEntity.ok(ApiResponse.success(StockTransferResponse.from(view)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResult<StockTransferListItemView>>> page(
            @RequestParam(required = false) Long sourceWarehouseId,
            @RequestParam(required = false) Long targetWarehouseId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) java.time.LocalDateTime from,
            @RequestParam(required = false) java.time.LocalDateTime to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageStockTransferQuery query = new PageStockTransferQuery(
                sourceWarehouseId, targetWarehouseId, status, from, to, page, size);
        return ResponseEntity.ok(ApiResponse.success(pageHandler.handle(query)));
    }
}
