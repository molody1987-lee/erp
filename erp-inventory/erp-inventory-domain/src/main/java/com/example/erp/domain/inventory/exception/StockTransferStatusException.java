package com.example.erp.domain.inventory.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 调拨单状态不允许流转时抛出。
 */
public class StockTransferStatusException extends DomainException {

    public StockTransferStatusException(String message) {
        super(message);
    }
}
