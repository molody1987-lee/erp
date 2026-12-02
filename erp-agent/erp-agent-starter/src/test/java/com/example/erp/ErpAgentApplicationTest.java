package com.example.erp;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 只验证 Bean 装配与端口实现是否齐全，不启动 Web 容器。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ErpAgentApplicationTest {

    @Test
    void contextLoads() {
    }
}
