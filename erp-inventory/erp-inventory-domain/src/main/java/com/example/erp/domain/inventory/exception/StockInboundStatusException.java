package com.example.erp.domain.inventory.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 入库单状态不允许流转时抛出。
 */
public class StockInboundStatusException extends DomainException {

    public StockInboundStatusException(String message) {
        super(message);
    }
}
