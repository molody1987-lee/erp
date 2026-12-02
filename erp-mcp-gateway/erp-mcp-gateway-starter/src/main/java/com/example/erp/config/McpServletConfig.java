package com.example.erp.config;

import io.modelcontextprotocol.modern.server.transport.HttpServletMcpTransport;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 把 MCP Servlet 传输注册到 /mcp。
 */
@Configuration
public class McpServletConfig {

    @Bean
    public ServletRegistrationBean<HttpServletMcpTransport> mcpServlet(HttpServletMcpTransport transport) {
        return new ServletRegistrationBean<>(transport, "/mcp");
    }
}
