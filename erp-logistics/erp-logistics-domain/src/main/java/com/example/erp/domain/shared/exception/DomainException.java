package com.example.erp.domain.shared.exception;

/**
 * 领域异常基类。
 */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }
}
