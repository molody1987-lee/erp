package com.example.erp.interfaces.order;

import com.example.erp.application.order.query.PageResult;
import com.example.erp.application.order.command.CancelSalesOrderCommand;
import com.example.erp.application.order.command.CancelSalesOrderHandler;
import com.example.erp.application.order.command.CreateSalesOrderCommand;
import com.example.erp.application.order.command.CreateSalesOrderHandler;
import com.example.erp.application.order.command.DeleteSalesOrderCommand;
import com.example.erp.application.order.command.DeleteSalesOrderHandler;
import com.example.erp.application.order.command.ModifySalesOrderCommand;
import com.example.erp.application.order.command.ModifySalesOrderHandler;
import com.example.erp.application.order.command.PaySalesOrderCommand;
import com.example.erp.application.order.command.PaySalesOrderHandler;
import com.example.erp.application.order.command.SalesOrderItemCommand;
import com.example.erp.application.order.command.ShipSalesOrderCommand;
import com.example.erp.application.order.command.ShipSalesOrderHandler;
import com.example.erp.application.order.command.SignSalesOrderCommand;
import com.example.erp.application.order.command.SignSalesOrderHandler;
import com.example.erp.application.order.command.SubmitSalesOrderCommand;
import com.example.erp.application.order.command.SubmitSalesOrderHandler;
import com.example.erp.application.order.query.GetSalesOrderQuery;
import com.example.erp.application.order.query.GetSalesOrderQueryHandler;
import com.example.erp.application.order.query.PageSalesOrderQuery;
import com.example.erp.application.order.query.PageSalesOrderQueryHandler;
import com.example.erp.application.order.query.SalesOrderListItemView;
import com.example.erp.application.order.query.SalesOrderView;
import com.example.erp.interfaces.common.ApiResponse;
import com.example.erp.interfaces.order.request.CancelSalesOrderRequest;
import com.example.erp.interfaces.order.request.CreateSalesOrderRequest;
import com.example.erp.interfaces.order.request.ModifySalesOrderRequest;
import com.example.erp.interfaces.order.request.PaySalesOrderRequest;
import com.example.erp.interfaces.order.request.SalesOrderItemRequest;
import com.example.erp.interfaces.order.request.ShipSalesOrderRequest;
import com.example.erp.interfaces.order.request.SignSalesOrderRequest;
import com.example.erp.interfaces.order.request.SubmitSalesOrderRequest;
import com.example.erp.interfaces.order.response.CreateSalesOrderResponse;
import com.example.erp.interfaces.order.response.SalesOrderResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/sales-orders")
@RequiredArgsConstructor
public class SalesOrderController {

    private final CreateSalesOrderHandler createHandler;
    private final ModifySalesOrderHandler modifyHandler;
    private final SubmitSalesOrderHandler submitHandler;
    private final PaySalesOrderHandler payHandler;
    private final ShipSalesOrderHandler shipHandler;
    private final SignSalesOrderHandler signHandler;
    private final CancelSalesOrderHandler cancelHandler;
    private final DeleteSalesOrderHandler deleteHandler;
    private final GetSalesOrderQueryHandler getQueryHandler;
    private final PageSalesOrderQueryHandler pageQueryHandler;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreateSalesOrderResponse> create(
            @RequestBody @Valid CreateSalesOrderRequest request) {
        CreateSalesOrderCommand command = new CreateSalesOrderCommand(
                request.customerId(), request.customerName(),
                request.warehouseId(), toItemCommands(request.items()));
        return ApiResponse.success(
                CreateSalesOrderResponse.from(createHandler.handle(command)));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> modify(
            @PathVariable Long id,
            @RequestBody @Valid ModifySalesOrderRequest request) {
        ModifySalesOrderCommand command = new ModifySalesOrderCommand(
                id, request.customerId(), request.customerName(),
                request.warehouseId(), toItemCommands(request.items()));
        modifyHandler.handle(command);
        return ApiResponse.success();
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<Void> submit(
            @PathVariable Long id,
            @RequestBody @Valid SubmitSalesOrderRequest request) {
        submitHandler.handle(new SubmitSalesOrderCommand(id, request.operatorId()));
        return ApiResponse.success();
    }

    @PostMapping("/{id}/pay")
    public ApiResponse<Void> pay(
            @PathVariable Long id,
            @RequestBody @Valid PaySalesOrderRequest request) {
        payHandler.handle(new PaySalesOrderCommand(id, request.operatorId()));
        return ApiResponse.success();
    }

    @PostMapping("/{id}/ship")
    public ApiResponse<Void> ship(
            @PathVariable Long id,
            @RequestBody @Valid ShipSalesOrderRequest request) {
        shipHandler.handle(new ShipSalesOrderCommand(id, request.operatorId()));
        return ApiResponse.success();
    }

    @PostMapping("/{id}/sign")
    public ApiResponse<Void> sign(
            @PathVariable Long id,
            @RequestBody @Valid SignSalesOrderRequest request) {
        signHandler.handle(new SignSalesOrderCommand(id, request.operatorId()));
        return ApiResponse.success();
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(
            @PathVariable Long id,
            @RequestBody @Valid CancelSalesOrderRequest request) {
        cancelHandler.handle(new CancelSalesOrderCommand(id, request.operatorId()));
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        deleteHandler.handle(new DeleteSalesOrderCommand(id));
    }

    @GetMapping("/{id}")
    public ApiResponse<SalesOrderResponse> get(@PathVariable Long id) {
        SalesOrderView view = getQueryHandler.handle(new GetSalesOrderQuery(id));
        return ApiResponse.success(SalesOrderResponse.from(view));
    }

    @GetMapping
    public ApiResponse<PageResult<SalesOrderListItemView>> page(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String customerName,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {

        LocalDateTime from = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime to = toDate != null ? toDate.atTime(LocalTime.MAX) : null;

        PageSalesOrderQuery query = new PageSalesOrderQuery(
                status, customerName, from, to, page, size);
        return ApiResponse.success(pageQueryHandler.handle(query));
    }

    private List<SalesOrderItemCommand> toItemCommands(List<SalesOrderItemRequest> items) {
        return items.stream()
                .map(i -> new SalesOrderItemCommand(
                        i.productId(), i.productName(), i.quantity(), i.unitPrice()))
                .toList();
    }
}
