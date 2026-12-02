package com.example.erp.interfaces.common;

import com.example.erp.domain.inventory.exception.InvalidStockInboundException;
import com.example.erp.domain.inventory.exception.InvalidStockTransferException;
import com.example.erp.domain.inventory.exception.StockInboundNotFoundException;
import com.example.erp.domain.inventory.exception.StockInboundStatusException;
import com.example.erp.domain.inventory.exception.StockReservationStatusException;
import com.example.erp.domain.inventory.exception.StockTransferNotFoundException;
import com.example.erp.domain.inventory.exception.StockTransferStatusException;
import com.example.erp.domain.inventory.model.StockBalanceEntity;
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

    // 404：入库单不存在
    @ExceptionHandler(StockInboundNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleInboundNotFound(StockInboundNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(40401, e.getMessage()));
    }

    // 404：调拨单不存在
    @ExceptionHandler(StockTransferNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleTransferNotFound(StockTransferNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(40402, e.getMessage()));
    }

    // 400：明细为空、数量非法等参数问题
    @ExceptionHandler(InvalidStockInboundException.class)
    public ResponseEntity<ErrorResponse> handleInvalidInbound(InvalidStockInboundException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(40001, e.getMessage()));
    }

    // 400：调拨参数问题
    @ExceptionHandler(InvalidStockTransferException.class)
    public ResponseEntity<ErrorResponse> handleInvalidTransfer(InvalidStockTransferException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(40002, e.getMessage()));
    }

    // 409：入库状态非法
    @ExceptionHandler(StockInboundStatusException.class)
    public ResponseEntity<ErrorResponse> handleInboundStatus(StockInboundStatusException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(40901, e.getMessage()));
    }

    // 409：调拨状态非法
    @ExceptionHandler(StockTransferStatusException.class)
    public ResponseEntity<ErrorResponse> handleTransferStatus(StockTransferStatusException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(40901, e.getMessage()));
    }

    // 409：库存不足
    @ExceptionHandler(StockBalanceEntity.InsufficientStockException.class)
    public ResponseEntity<ErrorResponse> handleInsufficientStock(StockBalanceEntity.InsufficientStockException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(40903, e.getMessage()));
    }

    // 409：锁定记录状态非法（不存在或状态不允许当前操作）
    @ExceptionHandler(StockReservationStatusException.class)
    public ResponseEntity<ErrorResponse> handleReservationStatus(StockReservationStatusException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(40904, e.getMessage()));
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

    public record ErrorResponse(int code, String message) {
    }
}
