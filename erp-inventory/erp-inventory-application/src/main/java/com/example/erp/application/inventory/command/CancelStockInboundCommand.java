package com.example.erp.application.inventory.command;

/**
 * 取消入库。
 */
public record CancelStockInboundCommand(Long id, Long operatorId) {
}
