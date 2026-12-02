package com.example.erp.application.order.command;

/**
 * 取消销售订单命令。
 */
public record CancelSalesOrderCommand(Long id, Long operatorId) {
}
