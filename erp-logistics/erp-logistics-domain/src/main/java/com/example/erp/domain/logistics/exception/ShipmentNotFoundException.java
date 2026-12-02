package com.example.erp.domain.logistics.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 物流单不存在。
 */
public class ShipmentNotFoundException extends DomainException {

    public ShipmentNotFoundException(String message) {
        super(message);
    }
}
