package com.example.erp.domain.supplier.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 供应商履约记录不存在。
 */
public class SupplierFulfillmentNotFoundException extends DomainException {

    public SupplierFulfillmentNotFoundException(String message) {
        super(message);
    }
}
