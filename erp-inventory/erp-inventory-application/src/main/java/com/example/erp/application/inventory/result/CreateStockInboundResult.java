package com.example.erp.application.inventory.result;

/**
 * 创建入库单的返回结果（仅含主键与业务编号，无读模型字段）。
 */
public record CreateStockInboundResult(Long id, String orderNo) {
}
