package com.example.erp.interfaces.common;

import com.example.erp.application.order.exception.InventoryOperationException;
import com.example.erp.domain.order.exception.InvalidSalesOrderException;
import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import com.example.erp.domain.order.exception.SalesOrderStatusException;
import com.example.erp.domain.shared.exception.DomainException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 全局异常处理：将领域异常和参数异常统一转换为 HTTP 响应。
 * Controller 内禁止写 try-catch。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 404：销售订单不存在
    @ExceptionHandler(SalesOrderNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleSalesOrderNotFound(SalesOrderNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(40401, e.getMessage()));
    }

    // 400：销售订单参数问题
    @ExceptionHandler(InvalidSalesOrderException.class)
    public ResponseEntity<ErrorResponse> handleInvalidSalesOrder(InvalidSalesOrderException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(40001, e.getMessage()));
    }

    // 409：销售订单状态非法
    @ExceptionHandler(SalesOrderStatusException.class)
    public ResponseEntity<ErrorResponse> handleSalesOrderStatus(SalesOrderStatusException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(40901, e.getMessage()));
    }

    // 409：其他领域异常（含乐观锁冲突等）
    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ErrorResponse> handleDomain(DomainException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(40902, e.getMessage()));
    }

    // 400：IllegalArgumentException
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(40002, e.getMessage()));
    }

    // 400：@Valid 校验失败
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(40003, message));
    }

    // 502：下游库存服务调用失败
    @ExceptionHandler(InventoryOperationException.class)
    public ResponseEntity<ErrorResponse> handleInventoryOperation(InventoryOperationException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(new ErrorResponse(50201, e.getMessage()));
    }

    public record ErrorResponse(int code, String message) {
    }
}
