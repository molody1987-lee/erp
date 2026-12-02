package com.example.erp.infrastructure.agent.tool;

/**
 * 到货诊断数据源：把四个下游服务的结果收敛成工具可直接返回的视图。
 *
 * 实现可以是真实 HTTP 调用，测试中可替换为假数据源。
 */
public interface DeliveryDataSource {

    OrderStatusView order(String orderNo);

    LogisticsView logistics(String orderNo);

    WarehouseView warehouse(String orderNo);

    SupplierView supplier(String orderNo);
}
