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
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.service.tool.ToolExecutionResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 方案 A 数据源：通过 MCP 客户端调用 erp-mcp-gateway 暴露的四个工具。
 *
 * 工具返回 JSON 文本；工具错误（isError=true）转为异常，由诊断图走证据缺口分支。
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "erp.agent.data-source", havingValue = "mcp", matchIfMissing = true)
public class McpDeliveryDataSource implements DeliveryDataSource {

    private final ObjectProvider<McpClient> clientProvider;
    private final ObjectMapper objectMapper;

    @Override
    public OrderStatusView order(String orderNo) {
        JsonNode node = call("queryOrderStatus", orderNo);
        // MCP 工具返回采购单状态字符串，发货判断仍以物流节点为准
        return new OrderStatusView(
                node.path("orderNo").asText(orderNo),
                OrderStatus.CONFIRMED,
                null,
                node.path("supplierName").asText(null));
    }

    @Override
    public LogisticsView logistics(String orderNo) {
        JsonNode node = call("queryLogistics", orderNo);
        return new LogisticsView(
                node.path("orderNo").asText(orderNo),
                node.path("trackingNo").asText(null),
                DownstreamStatus.parse(LogisticsStatus.class, node.path("status").asText(null), "logistics"),
                node.path("lastNode").asText(null),
                node.path("updatedAt").asText(null));
    }

    @Override
    public WarehouseView warehouse(String orderNo) {
        JsonNode node = call("queryWarehouseOperation", orderNo);
        return new WarehouseView(
                node.path("orderNo").asText(orderNo),
                node.path("warehouseId").asLong(0L),
                DownstreamStatus.parse(WarehouseStatus.class, node.path("status").asText(null), "warehouse"),
                0);
    }

    @Override
    public SupplierView supplier(String orderNo) {
        JsonNode node = call("querySupplier", orderNo);
        return new SupplierView(
                node.path("supplierCode").asText(null),
                DownstreamStatus.parse(SupplierStatus.class, node.path("status").asText(null), "supplier"),
                node.path("lastResponseAt").asText(null));
    }

    private JsonNode call(String toolName, String orderNo) {
        try {
            String arguments = objectMapper.writeValueAsString(Map.of("orderNo", orderNo));
            ToolExecutionResult result = client().executeTool(
                    ToolExecutionRequest.builder()
                            .name(toolName)
                            .arguments(arguments)
                            .build());

            if (result.isError()) {
                throw new IllegalStateException(result.resultText());
            }
            return objectMapper.readTree(result.resultText());
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("MCP 工具调用失败：" + toolName, e);
        }
    }

    private McpClient client() {
        return clientProvider.getObject();
    }
}
