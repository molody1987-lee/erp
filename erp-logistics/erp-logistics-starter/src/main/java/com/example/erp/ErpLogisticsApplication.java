package com.example.erp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ERP 物流服务启动类。
 */
@SpringBootApplication
@MapperScan("com.example.erp.infrastructure.logistics.persistence.mapper")
public class ErpLogisticsApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpLogisticsApplication.class, args);

    }
}
