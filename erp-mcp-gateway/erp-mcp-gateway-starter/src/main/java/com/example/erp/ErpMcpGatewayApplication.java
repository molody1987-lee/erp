package com.example.erp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * ERP MCP 网关启动类。
 */
@SpringBootApplication
@EnableFeignClients
public class ErpMcpGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpMcpGatewayApplication.class, args);

    }
}
