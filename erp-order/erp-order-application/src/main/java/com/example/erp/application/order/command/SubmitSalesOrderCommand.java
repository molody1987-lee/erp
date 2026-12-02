package com.example.erp.application.order.command;

/**
 * 提交销售订单命令。
 */
public record SubmitSalesOrderCommand(Long id, Long operatorId) {
}
