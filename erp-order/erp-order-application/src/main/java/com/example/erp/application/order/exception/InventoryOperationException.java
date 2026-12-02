package com.example.erp.application.order.exception;

/**
 * 调用库存服务失败（库存不足、服务不可用等）。
 */
public class InventoryOperationException extends RuntimeException {

    public InventoryOperationException(String message) {
        super(message);
    }

    public InventoryOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
