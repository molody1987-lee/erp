package com.example.erp.infrastructure.agent.client;

import com.example.erp.domain.agent.diagnosis.LogisticsStatus;
import com.example.erp.domain.agent.diagnosis.OrderStatus;
import com.example.erp.domain.agent.diagnosis.SupplierStatus;
import com.example.erp.domain.agent.diagnosis.WarehouseStatus;
import com.example.erp.infrastructure.agent.tool.DeliveryDataSource;
import com.example.erp.infrastructure.agent.tool.LogisticsView;
import com.example.erp.infrastructure.agent.tool.OrderStatusView;
import com.example.erp.infrastructure.agent.tool.SupplierView;
import com.example.erp.infrastructure.agent.tool.WarehouseView;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 真实服务数据源：通过 OpenFeign 调用 purchase / logistics / inventory / supplier。
 *
 * 下游 404 视为「无记录」并映射为业务的缺失状态；其他 4xx/5xx、超时直接抛出，
 * 由诊断图的 collect 节点走证据缺口分支。
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "erp.agent.data-source", havingValue = "http")
public class HttpDeliveryDataSource implements DeliveryDataSource {

    private final PurchaseOrderClient purchaseOrderClient;
    private final LogisticsClient logisticsClient;
    private final InventoryClient inventoryClient;
    private final SupplierClient supplierClient;

    @Override
    public OrderStatusView order(String orderNo) {
        PurchaseOrderDTO dto = unwrap(purchaseOrderClient.getByNo(orderNo));
        // 采购单状态只表示下单进度，发货状态以物流节点为准
        return new OrderStatusView(dto.orderNo(), OrderStatus.CONFIRMED, null, dto.supplierName());
    }

    @Override
    public LogisticsView logistics(String orderNo) {
        try {
            ShipmentDTO dto = unwrap(logisticsClient.get(orderNo));
            return new LogisticsView(
                    dto.orderNo(),
                    dto.trackingNo(),
                    LogisticsStatus.valueOf(dto.status()),
                    dto.lastNode(),
                    dto.updatedAt());
        } catch (FeignException.NotFound e) {
            return new LogisticsView(orderNo, null, LogisticsStatus.NOT_SHIPPED, "无物流记录", null);
        }
    }

    @Override
    public WarehouseView warehouse(String orderNo) {
        try {
            WarehouseOperationDTO dto = unwrap(inventoryClient.get(orderNo));
            return new WarehouseView(
                    dto.orderNo(),
                    dto.warehouseId() == null ? 0L : dto.warehouseId(),
                    WarehouseStatus.valueOf(dto.status()),
                    0);
        } catch (FeignException.NotFound e) {
            return new WarehouseView(orderNo, 0L, WarehouseStatus.NOT_INBOUND, 0);
        }
    }

    @Override
    public SupplierView supplier(String orderNo) {
        SupplierFulfillmentDTO dto = unwrap(supplierClient.get(orderNo));
        return new SupplierView(
                dto.supplierCode(),
                SupplierStatus.valueOf(dto.status()),
                dto.lastResponseAt());
    }

    private static <T> T unwrap(ApiEnvelope<T> envelope) {
        if (envelope == null || !envelope.isSuccess()) {
            throw new IllegalStateException("下游服务返回异常："
                    + (envelope == null ? "无响应" : envelope.message()));
        }
        return envelope.data();
    }
}
