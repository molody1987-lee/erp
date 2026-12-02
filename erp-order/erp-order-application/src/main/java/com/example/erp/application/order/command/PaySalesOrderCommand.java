package com.example.erp.application.order.command;

/**
 * 标记已支付命令。
 */
public record PaySalesOrderCommand(Long id, Long operatorId) {
}
