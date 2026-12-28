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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 真实服务数据源：通过 OpenFeign 调用 purchase / logistics / inventory / supplier。
 *
 * <p>错误语义：
 * <ul>
 *   <li>404 且响应体带业务错误码（如 40401 记录不存在）→ 视为「无记录」，映射为业务缺失状态；</li>
 *   <li>404 但响应体不是业务错误码（路由不存在、网关配置错误）→ 抛出，走证据缺口，禁止当作「未发货」；</li>
 *   <li>其他 4xx/5xx、超时、状态值无法识别 → 抛出，由诊断图 collect 节点走证据缺口分支。</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "erp.agent.data-source", havingValue = "http")
public class HttpDeliveryDataSource implements DeliveryDataSource {

    private final PurchaseOrderClient purchaseOrderClient;
    private final LogisticsClient logisticsClient;
    private final InventoryClient inventoryClient;
    private final SupplierClient supplierClient;
    private final ObjectMapper objectMapper;

    @Override
    public OrderStatusView order(String orderNo) {
        PurchaseOrderDTO dto = unwrap(purchaseOrderClient.getByNo(orderNo));
        // 采购单状态域为 DRAFT/SUBMITTED/CANCELLED，不代表履约阶段；发货状态以物流节点为准
        return new OrderStatusView(dto.orderNo(), OrderStatus.CONFIRMED, null, dto.supplierName());
    }

    @Override
    public LogisticsView logistics(String orderNo) {
        try {
            ShipmentDTO dto = unwrap(logisticsClient.get(orderNo));
            return new LogisticsView(
                    dto.orderNo(),
                    dto.trackingNo(),
                    DownstreamStatus.parse(LogisticsStatus.class, dto.status(), "logistics"),
                    dto.lastNode(),
                    dto.updatedAt());
        } catch (FeignException.NotFound e) {
            rethrowUnlessBusinessNotFound(e);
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
                    DownstreamStatus.parse(WarehouseStatus.class, dto.status(), "warehouse"),
                    0);
        } catch (FeignException.NotFound e) {
            rethrowUnlessBusinessNotFound(e);
            return new WarehouseView(orderNo, 0L, WarehouseStatus.NOT_INBOUND, 0);
        }
    }

    @Override
    public SupplierView supplier(String orderNo) {
        SupplierFulfillmentDTO dto = unwrap(supplierClient.get(orderNo));
        return new SupplierView(
                dto.supplierCode(),
                DownstreamStatus.parse(SupplierStatus.class, dto.status(), "supplier"),
                dto.lastResponseAt());
    }

    private static <T> T unwrap(ApiEnvelope<T> envelope) {
        if (envelope == null || !envelope.isSuccess()) {
            throw new IllegalStateException("下游服务返回异常："
                    + (envelope == null ? "无响应" : envelope.message()));
        }
        return envelope.data();
    }

    /**
     * 只有携带业务错误码的 404 才代表「记录不存在」。
     * 路由写错同样返回 404，若一并折叠为「未发货 / 未入库」，会把配置问题静默判成业务结论。
     */
    private void rethrowUnlessBusinessNotFound(FeignException.NotFound e) {
        if (!isBusinessNotFound(e)) {
            throw e;
        }
    }

    private boolean isBusinessNotFound(FeignException.NotFound e) {
        String body = e.contentUTF8();
        if (body == null || body.isBlank()) {
            return false;
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            return node != null && node.hasNonNull("code") && node.get("code").isIntegralNumber();
        } catch (Exception ex) {
            return false;
        }
    }
}
