package com.example.erp.infrastructure.inventory.client;

import feign.Request.Options;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * OpenFeign 配置：超时 + 日志级别。
 */
@Configuration
public class FeignConfig {

    @Bean
    public Options feignOptions() {
        return new Options(
                5, TimeUnit.SECONDS,   // connect timeout
                30, TimeUnit.SECONDS,  // read timeout（库存锁定可能需要一点时间）
                true                   // follow redirects
        );
    }
}
