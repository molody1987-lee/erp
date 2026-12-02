package com.example.erp.infrastructure.gateway.client;

/**
 * 下游服务统一响应信封。
 */
public record ApiEnvelope<T>(int code, String message, T data) {

    public boolean isSuccess() {
        return code == 0 && data != null;
    }
}
