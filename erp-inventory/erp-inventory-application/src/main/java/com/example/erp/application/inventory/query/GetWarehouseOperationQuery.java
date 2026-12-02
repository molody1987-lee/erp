package com.example.erp.application.inventory.query;

/**
 * 按来源采购单号查询仓库作业状态。
 */
public record GetWarehouseOperationQuery(String orderNo) {
}
