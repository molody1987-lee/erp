package com.example.erp.application.gateway.port;

import com.example.erp.application.gateway.query.LogisticsView;
import com.example.erp.application.gateway.query.OrderStatusView;
import com.example.erp.application.gateway.query.SupplierFulfillmentView;
import com.example.erp.application.gateway.query.WarehouseOperationView;

/**
 * 下游 ERP 能力查询端口（出站端口，读侧）。
 */
public interface DeliveryQueryPort {

    OrderStatusView order(String orderNo);

    LogisticsView logistics(String orderNo);

    WarehouseOperationView warehouse(String orderNo);

    SupplierFulfillmentView supplier(String orderNo);
}
