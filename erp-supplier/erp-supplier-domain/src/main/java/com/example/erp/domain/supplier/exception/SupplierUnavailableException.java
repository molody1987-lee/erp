package com.example.erp.domain.supplier.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 供应商服务不可用（503 / 超时）。
 */
public class SupplierUnavailableException extends DomainException {

    public SupplierUnavailableException(String message) {
        super(message);
    }
}
