package com.example.erp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@MapperScan("com.example.erp.infrastructure.order.persistence.mapper")
@EnableFeignClients
public class ErpOrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(ErpOrderApplication.class, args);

    }
}
