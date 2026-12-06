package com.example.erp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ERP 供应商服务启动类。
 */
@SpringBootApplication
@MapperScan("com.example.erp.infrastructure.supplier.persistence.mapper")
public class ErpSupplierApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpSupplierApplication.class, args);

    }
}
