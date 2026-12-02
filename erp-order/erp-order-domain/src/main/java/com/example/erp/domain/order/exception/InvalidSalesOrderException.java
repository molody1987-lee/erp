package com.example.erp.domain.order.exception;

import com.example.erp.domain.shared.exception.DomainException;

/**
 * 销售订单参数/结构不合法异常。
 */
public class InvalidSalesOrderException extends DomainException {

    public InvalidSalesOrderException(String message) {
        super(message);
    }
}
