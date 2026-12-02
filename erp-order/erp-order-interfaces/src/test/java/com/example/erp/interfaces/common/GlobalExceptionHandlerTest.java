package com.example.erp.interfaces.common;

import com.example.erp.application.order.exception.InventoryOperationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 全局异常处理单元测试。
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("库存操作失败：返回 502 与 code 50201")
    void inventory_operation_exception_should_map_to_502() {
        ResponseEntity<GlobalExceptionHandler.ErrorResponse> response =
                handler.handleInventoryOperation(new InventoryOperationException("库存锁定失败"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(50201);
        assertThat(response.getBody().message()).isEqualTo("库存锁定失败");
    }
}
