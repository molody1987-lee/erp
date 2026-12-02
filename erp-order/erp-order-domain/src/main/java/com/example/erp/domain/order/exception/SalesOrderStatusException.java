package com.example.erp.domain.order.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 销售订单状态流转非法异常。
 */
public class SalesOrderStatusException extends DomainException {

    public SalesOrderStatusException(String message) {
        super(message);
    }
}
