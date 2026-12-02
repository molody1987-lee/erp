package com.example.erp.interfaces.common;

import com.example.erp.domain.supplier.exception.SupplierFulfillmentNotFoundException;
import com.example.erp.domain.supplier.exception.SupplierUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(SupplierFulfillmentNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(SupplierFulfillmentNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(40401, e.getMessage()));
    }

    @ExceptionHandler(SupplierUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleUnavailable(SupplierUnavailableException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponse(50301, e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(40001, e.getMessage()));
    }

    public record ErrorResponse(int code, String message) {
    }
}
