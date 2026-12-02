package com.example.erp.infrastructure.gateway.mcp;

import com.example.erp.application.gateway.query.GetLogisticsQuery;
import com.example.erp.application.gateway.query.GetLogisticsQueryHandler;
import com.example.erp.application.gateway.query.GetOrderStatusQuery;
import com.example.erp.application.gateway.query.GetOrderStatusQueryHandler;
import com.example.erp.application.gateway.query.GetSupplierFulfillmentQuery;
import com.example.erp.application.gateway.query.GetSupplierFulfillmentQueryHandler;
import com.example.erp.application.gateway.query.GetWarehouseOperationQuery;
import com.example.erp.application.gateway.query.GetWarehouseOperationQueryHandler;
import com.example.erp.domain.gateway.model.GatewayTool;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.modern.McpSchema;
import io.modelcontextprotocol.modern.server.McpSyncResponse;
import io.modelcontextprotocol.modern.server.feature.McpSyncTool;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * MCP 工具目录：把四个应用层查询用例包装成 MCP tools/call 处理器。
 */
@Component
@RequiredArgsConstructor
public class GatewayToolCatalog {

    private final GetOrderStatusQueryHandler orderStatusQueryHandler;
    private final GetLogisticsQueryHandler logisticsQueryHandler;
    private final GetWarehouseOperationQueryHandler warehouseOperationQueryHandler;
    private final GetSupplierFulfillmentQueryHandler supplierFulfillmentQueryHandler;
    private final ObjectMapper objectMapper;

    public List<McpSyncTool> tools() {
        return List.of(
                tool(GatewayTool.ORDER_STATUS, args -> orderStatusQueryHandler.handle(
                        new GetOrderStatusQuery(orderNo(args)))),
                tool(GatewayTool.LOGISTICS, args -> logisticsQueryHandler.handle(
                        new GetLogisticsQuery(orderNo(args)))),
                tool(GatewayTool.WAREHOUSE_OPERATION, args -> warehouseOperationQueryHandler.handle(
                        new GetWarehouseOperationQuery(orderNo(args)))),
                tool(GatewayTool.SUPPLIER, args -> supplierFulfillmentQueryHandler.handle(
                        new GetSupplierFulfillmentQuery(orderNo(args)))));
    }

    private McpSyncTool tool(GatewayTool meta, Function<Map<String, Object>, Object> invoker) {
        McpSchema.Tool definition = McpSchema.Tool
                .builder(meta.toolName(), orderNoSchema())
                .description(meta.description())
                .build();

        return McpSyncTool.of(definition, (context, request) -> {
            try {
                String json = objectMapper.writeValueAsString(invoker.apply(request.arguments()));
                return McpSyncResponse.result(McpSchema.CallToolResult.builder()
                        .addContent(McpSchema.TextContent.builder(json).build())
                        .isError(false)
                        .build());
            } catch (JsonProcessingException e) {
                return error("工具结果序列化失败：" + e.getMessage());
            } catch (RuntimeException e) {
                return error(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
        });
    }

    private static McpSyncResponse<McpSchema.CallToolOutcome> error(String message) {
        return McpSyncResponse.result(McpSchema.CallToolResult.builder()
                .addContent(McpSchema.TextContent.builder(message).build())
                .isError(true)
                .build());
    }

    private static Map<String, Object> orderNoSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "orderNo", Map.of(
                                "type", "string",
                                "description", "订单号，例如 PO-002")),
                "required", List.of("orderNo"));
    }

    private static String orderNo(Map<String, Object> arguments) {
        Object value = arguments == null ? null : arguments.get("orderNo");
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException("orderNo 不能为空");
        }
        return String.valueOf(value).trim();
    }
}
