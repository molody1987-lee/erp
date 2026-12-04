package com.example.erp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * ERP 智能体服务启动类。
 */
@SpringBootApplication
@EnableFeignClients
public class ErpAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpAgentApplication.class, args);

    }
}
