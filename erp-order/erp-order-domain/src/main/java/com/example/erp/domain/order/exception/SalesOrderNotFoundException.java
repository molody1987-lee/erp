package com.example.erp.domain.order.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 销售订单不存在异常。
 */
public class SalesOrderNotFoundException extends DomainException {

    public SalesOrderNotFoundException(String message) {
        super(message);
    }
}
