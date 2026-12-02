package com.example.erp.domain.shared;

/**
 * 领域异常基类。所有领域层自定义异常必须继承此类。
 */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }

    protected DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
