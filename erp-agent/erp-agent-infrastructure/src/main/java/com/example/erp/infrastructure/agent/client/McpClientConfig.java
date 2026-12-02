package com.example.erp.infrastructure.agent.client;

import dev.langchain4j.mcp.client.DefaultMcpClient;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.mcp.client.transport.McpTransport;
import dev.langchain4j.mcp.client.transport.http.StreamableHttpMcpTransport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

/**
 * MCP 客户端装配（方案 A）。
 *
 * 客户端延迟初始化：网关不可用时不影响 agent 启动，首次调用失败会走证据缺口分支。
 */
@Configuration
@ConditionalOnProperty(name = "erp.agent.data-source", havingValue = "mcp", matchIfMissing = true)
public class McpClientConfig {

    @Bean(destroyMethod = "close")
    @Lazy
    public McpClient mcpClient(@Value("${erp.mcp-gateway.url}") String gatewayUrl) {
        McpTransport transport = StreamableHttpMcpTransport.builder()
                .url(gatewayUrl)
                .build();

        return DefaultMcpClient.builder()
                .transport(transport)
                .clientName("erp-agent")
                .clientVersion("0.0.1-SNAPSHOT")
                .build();
    }
}
