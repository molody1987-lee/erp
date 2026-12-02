package com.example.erp.infrastructure.gateway.config;

import com.example.erp.infrastructure.gateway.mcp.GatewayToolCatalog;
import com.example.erp.infrastructure.gateway.mcp.InMemoryMcpToolRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.modern.McpSchema;
import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.feature.McpSyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.ToolsFeature;
import io.modelcontextprotocol.modern.server.transport.HttpServletMcpTransport;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MCP Server 装配：工具能力 + Streamable HTTP（Servlet）传输。
 */
@Configuration
public class McpServerConfig {

    @Bean
    public McpJsonMapper mcpJsonMapper(ObjectMapper objectMapper) {
        return new JacksonMcpJsonMapper(objectMapper);
    }

    @Bean
    public McpSyncToolRepository mcpSyncToolRepository(GatewayToolCatalog catalog) {
        return new InMemoryMcpToolRegistry(catalog.tools());
    }

    @Bean
    public McpServer mcpServer(McpJsonMapper jsonMapper, McpSyncToolRepository toolRepository) {
        return McpServer.builder()
                .serverInfo(McpSchema.Implementation
                        .builder("erp-mcp-gateway", "0.0.1-SNAPSHOT")
                        .build())
                .jsonMapper(jsonMapper)
                .feature(ToolsFeature.ofSync(toolRepository))
                .build();
    }

    @Bean
    public HttpServletMcpTransport mcpTransport(McpServer mcpServer, McpJsonMapper jsonMapper) {
        return HttpServletMcpTransport.builder(mcpServer)
                .jsonMapper(jsonMapper)
                .endpoint("/mcp")
                .build();
    }
}
