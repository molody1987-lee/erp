package com.example.erp.infrastructure.agent.tool;

import com.example.erp.domain.agent.diagnosis.LogisticsStatus;
import com.example.erp.domain.agent.diagnosis.OrderStatus;
import com.example.erp.domain.agent.diagnosis.SupplierStatus;
import com.example.erp.domain.agent.diagnosis.WarehouseStatus;

import java.util.Locale;

/**
 * 测试用数据源：复现 PO-001~004 四个诊断场景，不发起真实 HTTP 调用。
 */
public class FakeDeliveryDataSource implements DeliveryDataSource {

    @Override
    public OrderStatusView order(String orderNo) {
        return new OrderStatusView(orderNo, OrderStatus.CONFIRMED, "2026-11-25", "测试供应商");
    }

    @Override
    public LogisticsView logistics(String orderNo) {
        return switch (scenario(orderNo)) {
            case "PO-002" -> new LogisticsView(
                    orderNo, "SF1000000002", LogisticsStatus.ARRIVED_AT_WAREHOUSE,
                    "上海仓", "2026-11-23T08:10:00");
            case "PO-003" -> new LogisticsView(
                    orderNo, "SF1000000003", LogisticsStatus.NOT_SHIPPED,
                    "供应商仓库", "2026-11-22T18:00:00");
            case "PO-004" -> new LogisticsView(
                    orderNo, "SF1000000004", LogisticsStatus.DELAYED,
                    "杭州分拨中心", "2026-11-23T06:30:00");
            default -> new LogisticsView(
                    orderNo, "SF1000000001", LogisticsStatus.IN_TRANSIT,
                    "苏州中转场", "2026-11-23T07:20:00");
        };
    }

    @Override
    public WarehouseView warehouse(String orderNo) {
        if ("PO-002".equals(scenario(orderNo))) {
            return new WarehouseView(orderNo, 1L, WarehouseStatus.PENDING_INBOUND, 12);
        }
        return new WarehouseView(orderNo, 1L, WarehouseStatus.NOT_INBOUND, 3);
    }

    @Override
    public SupplierView supplier(String orderNo) {
        if ("PO-001".equals(scenario(orderNo))) {
            throw new RuntimeException("供应商服务返回 503");
        }
        if ("PO-003".equals(scenario(orderNo))) {
            return new SupplierView("SUP-003", SupplierStatus.OUT_OF_STOCK, "2026-11-22T17:45:00");
        }
        return new SupplierView("SUP-002", SupplierStatus.NORMAL, "2026-11-23T08:00:00");
    }

    private static String scenario(String orderNo) {
        return orderNo == null ? "" : orderNo.trim().toUpperCase(Locale.ROOT);
    }
}
