package com.example.erp.domain.inventory.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 入库单参数非法时抛出（明细为空、数量非法等）。
 */
public class InvalidStockInboundException extends DomainException {

    public InvalidStockInboundException(String message) {
        super(message);
    }
}
