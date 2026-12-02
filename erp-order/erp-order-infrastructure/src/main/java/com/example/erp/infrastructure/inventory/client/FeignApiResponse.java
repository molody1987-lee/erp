package com.example.erp.infrastructure.inventory.client;

/**
 * OpenFeign 统一响应包装（和 inventory 侧 ApiResponse 同结构，但独立定义）。
 */
public record FeignApiResponse<T>(int code, String message, T data) {

    public boolean isSuccess() {
        return code == 0;
    }
}
