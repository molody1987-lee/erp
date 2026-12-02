package com.example.erp.domain.inventory.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 调拨单参数非法时抛出（源仓 == 目标仓、明细为空等）。
 */
public class InvalidStockTransferException extends DomainException {

    public InvalidStockTransferException(String message) {
        super(message);
    }
}
