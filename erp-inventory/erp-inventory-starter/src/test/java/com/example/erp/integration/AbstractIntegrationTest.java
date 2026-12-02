package com.example.erp.integration;

import com.mysql.cj.jdbc.Driver;
import org.junit.jupiter.api.Assumptions;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * 集成测试基类：启动 Testcontainers MySQL 8.x。
 *
 * 运行要求：Docker Desktop / Engine 必须可用。
 * 如果 Docker 不可用，测试会被自动跳过（AssumptionViolatedException）。
 *
 * schema.sql（src/main/resources）通过 spring.sql.init.mode=always 自动初始化。
 */
@Testcontainers
public abstract class AbstractIntegrationTest {

    /**
     * MySQL 8.4 LTS（与 AGENTS.md "MySQL 8.x" 一致）。
     */
    @Container
    protected static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("erp_integration")
            .withUsername("root")
            .withPassword("root")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci");

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        // Docker 不可用时跳过所有集成测试
        boolean dockerAvailable = checkDockerAvailable();
        Assumptions.assumeTrue(dockerAvailable, "Docker 不可用，跳过集成测试");

        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", Driver.class::getName);
        // 启动时自动执行 schema.sql（已编译进 classpath）
        registry.add("spring.sql.init.mode", () -> "always");
        registry.add("spring.sql.init.continue-on-error", () -> "true");
    }

    private static boolean checkDockerAvailable() {
        try {
            DockerClientFactory.instance().client();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
