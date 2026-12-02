package com.example.erp.infrastructure.gateway.mcp;

import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.feature.McpSyncTool;
import io.modelcontextprotocol.modern.server.feature.McpSyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.ToolsPage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内存 MCP 工具注册表：登记「工具名 → McpSyncTool」。
 *
 * 供 MCP SDK 的 ToolsFeature 处理 tools/list（列出工具定义）与 tools/call（按名查找并执行）。
 * 不持久化、不承载业务数据；业务查询由工具 handler 调用 application 的 DeliveryQueryPort 完成。
 */
public class InMemoryMcpToolRegistry implements McpSyncToolRepository {

    private final Map<String, McpSyncTool> tools;

    public InMemoryMcpToolRegistry(List<McpSyncTool> tools) {
        Map<String, McpSyncTool> registry = new LinkedHashMap<>();
        for (McpSyncTool tool : tools) {
            registry.put(tool.definition().name(), tool);
        }
        this.tools = Map.copyOf(registry);
    }

    @Override
    public ToolsPage list(McpRequestContext context, String cursor) {
        return ToolsPage.of(tools.values().stream().map(McpSyncTool::definition).toList());
    }

    @Override
    public McpSyncTool find(McpRequestContext context, String name) {
        return tools.get(name);
    }
}
