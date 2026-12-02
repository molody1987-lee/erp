package com.example.erp.domain.inventory.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 调拨单不存在时抛出。
 */
public class StockTransferNotFoundException extends DomainException {

    public StockTransferNotFoundException(Long id) {
        super("调拨单不存在：" + id);
    }
}
