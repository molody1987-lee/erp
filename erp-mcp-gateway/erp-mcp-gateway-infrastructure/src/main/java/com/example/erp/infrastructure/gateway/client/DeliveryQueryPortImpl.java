package com.example.erp.infrastructure.gateway.client;

import com.example.erp.application.gateway.port.DeliveryQueryPort;
import com.example.erp.application.gateway.query.LogisticsView;
import com.example.erp.application.gateway.query.OrderStatusView;
import com.example.erp.application.gateway.query.SupplierFulfillmentView;
import com.example.erp.application.gateway.query.WarehouseOperationView;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import static com.example.erp.application.gateway.query.DeliveryStatusCodes.LOGISTICS_NOT_SHIPPED;
import static com.example.erp.application.gateway.query.DeliveryStatusCodes.WAREHOUSE_NOT_INBOUND;

/**
 * {@link DeliveryQueryPort} 的 OpenFeign 实现。
 *
 * 404 视为「无记录」；其他 4xx/5xx 直接抛出，由 MCP 工具处理器转换为工具错误。
 */
@Repository
@RequiredArgsConstructor
public class DeliveryQueryPortImpl implements DeliveryQueryPort {

    private final PurchaseOrderClient purchaseOrderClient;
    private final LogisticsClient logisticsClient;
    private final InventoryClient inventoryClient;
    private final SupplierClient supplierClient;

    @Override
    public OrderStatusView order(String orderNo) {
        PurchaseOrderDTO dto = unwrap(purchaseOrderClient.getByNo(orderNo));
        return new OrderStatusView(dto.orderNo(), dto.status(), dto.supplierName());
    }

    @Override
    public LogisticsView logistics(String orderNo) {
        try {
            ShipmentDTO dto = unwrap(logisticsClient.get(orderNo));
            return new LogisticsView(
                    dto.orderNo(), dto.trackingNo(), dto.status(), dto.lastNode(), dto.updatedAt());
        } catch (FeignException.NotFound e) {
            return new LogisticsView(orderNo, null, LOGISTICS_NOT_SHIPPED, "无物流记录", null);
        }
    }

    @Override
    public WarehouseOperationView warehouse(String orderNo) {
        try {
            WarehouseOperationDTO dto = unwrap(inventoryClient.get(orderNo));
            return new WarehouseOperationView(
                    dto.orderNo(), dto.warehouseId(), dto.status(), dto.updatedAt());
        } catch (FeignException.NotFound e) {
            return new WarehouseOperationView(orderNo, null, WAREHOUSE_NOT_INBOUND, null);
        }
    }

    @Override
    public SupplierFulfillmentView supplier(String orderNo) {
        SupplierFulfillmentDTO dto = unwrap(supplierClient.get(orderNo));
        return new SupplierFulfillmentView(
                dto.orderNo(), dto.supplierCode(), dto.supplierName(), dto.status(), dto.lastResponseAt());
    }

    private static <T> T unwrap(ApiEnvelope<T> envelope) {
        if (envelope == null || !envelope.isSuccess()) {
            throw new IllegalStateException("下游服务返回异常："
                    + (envelope == null ? "无响应" : envelope.message()));
        }
        return envelope.data();
    }
}
