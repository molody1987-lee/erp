package com.example.erp.domain.inventory.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 锁定记录状态异常（非法状态流转时抛出）。
 */
public class StockReservationStatusException extends DomainException {
    public StockReservationStatusException(String message) {
        super(message);
    }
}
