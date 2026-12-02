package com.example.erp.domain.inventory.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 入库单不存在时抛出。
 */
public class StockInboundNotFoundException extends DomainException {

    public StockInboundNotFoundException(Long id) {
        super("入库单不存在：" + id);
    }

    public StockInboundNotFoundException(String message) {
        super(message);
    }
}
