package com.example.erp.interfaces.inventory.response;

/**
 * 创建入库单的响应（仅返回主键与业务编号）。
 */
public record CreateStockInboundResponse(Long id, String orderNo) {

    public static CreateStockInboundResponse from(Long id, String orderNo) {
        return new CreateStockInboundResponse(id, orderNo);
    }
}
