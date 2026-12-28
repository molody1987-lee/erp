package com.example.erp;

import com.example.erp.domain.agent.diagnosis.LogisticsStatus;
import com.example.erp.domain.agent.diagnosis.OrderStatus;
import com.example.erp.domain.agent.diagnosis.SupplierStatus;
import com.example.erp.domain.agent.diagnosis.WarehouseStatus;
import com.example.erp.infrastructure.agent.client.HttpDeliveryDataSource;
import com.example.erp.infrastructure.agent.tool.LogisticsView;
import com.example.erp.infrastructure.agent.tool.OrderStatusView;
import com.example.erp.infrastructure.agent.tool.SupplierView;
import com.example.erp.infrastructure.agent.tool.WarehouseView;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 适配器集成测试：真实 Feign + 真实 HTTP + 真实 JSON 序列化，下游替换为本地 stub。
 *
 * 验证下游状态字符串到领域枚举的映射，以及 404 / 5xx / 非零 code / 超时 / 未知状态
 * 这些错误语义是否符合「无记录」与「证据缺口」的约定。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class HttpDeliveryDataSourceIntegrationTest {

    private static final String ROUTE_404_BODY =
            "{\"timestamp\":\"2026-12-25T10:00:00\",\"status\":404,\"error\":\"Not Found\",\"path\":\"/x\"}";
    private static final String BUSINESS_404_BODY = "{\"code\":40401,\"message\":\"记录不存在\"}";

    private static HttpServer stub;

    @Autowired
    private HttpDeliveryDataSource dataSource;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        try {
            stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            stub.createContext("/", HttpDeliveryDataSourceIntegrationTest::handle);
            stub.setExecutor(Executors.newCachedThreadPool());
            stub.start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String base = "http://127.0.0.1:" + stub.getAddress().getPort();
        registry.add("erp.agent.data-source", () -> "http");
        registry.add("erp.agent.llm.enabled", () -> "false");
        registry.add("erp.agent.llm.api-key", () -> "");
        registry.add("erp.agent.fault-injection", () -> "");
        registry.add("erp.purchase.base-url", () -> base);
        registry.add("erp.inventory.base-url", () -> base);
        registry.add("erp.logistics.base-url", () -> base);
        registry.add("erp.supplier.base-url", () -> base);
        registry.add("spring.cloud.openfeign.client.config.default.connect-timeout", () -> "500");
        registry.add("spring.cloud.openfeign.client.config.default.read-timeout", () -> "500");
    }

    // ---------- 正常映射 ----------

    @Test
    void should_map_logistics_status_when_downstream_returns_200() {
        LogisticsView view = dataSource.logistics("OK-001");

        assertThat(view.orderNo()).isEqualTo("OK-001");
        assertThat(view.status()).isEqualTo(LogisticsStatus.IN_TRANSIT);
        assertThat(view.trackingNo()).isEqualTo("SF100");
    }

    @Test
    void should_map_warehouse_status_when_downstream_returns_200() {
        WarehouseView view = dataSource.warehouse("OK-001");

        assertThat(view.inboundStatus()).isEqualTo(WarehouseStatus.PENDING_INBOUND);
        assertThat(view.warehouseId()).isEqualTo(1L);
    }

    @Test
    void should_map_supplier_status_when_downstream_returns_200() {
        SupplierView view = dataSource.supplier("OK-001");

        assertThat(view.status()).isEqualTo(SupplierStatus.NORMAL);
        assertThat(view.supplierCode()).isEqualTo("SUP-1");
    }

    @Test
    void should_map_order_when_downstream_returns_200() {
        OrderStatusView view = dataSource.order("OK-001");

        assertThat(view.orderNo()).isEqualTo("OK-001");
        assertThat(view.status()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(view.supplierName()).isEqualTo("测试供应商");
    }

    // ---------- 404 语义：业务无记录 vs 路由错误 ----------

    @Test
    void should_map_not_shipped_when_logistics_returns_business_404() {
        LogisticsView view = dataSource.logistics("MISSING");

        assertThat(view.status()).isEqualTo(LogisticsStatus.NOT_SHIPPED);
        assertThat(view.lastNode()).isEqualTo("无物流记录");
    }

    @Test
    void should_map_not_inbound_when_warehouse_returns_business_404() {
        WarehouseView view = dataSource.warehouse("MISSING");

        assertThat(view.inboundStatus()).isEqualTo(WarehouseStatus.NOT_INBOUND);
    }

    @Test
    void should_throw_when_logistics_returns_route_404() {
        assertThatThrownBy(() -> dataSource.logistics("ROUTE-404"))
                .isInstanceOf(FeignException.NotFound.class);
    }

    @Test
    void should_throw_when_supplier_returns_404() {
        assertThatThrownBy(() -> dataSource.supplier("MISSING"))
                .isInstanceOf(FeignException.NotFound.class);
    }

    // ---------- 错误语义：5xx / 非零 code / 超时 / 未知状态 ----------

    @Test
    void should_throw_when_downstream_returns_500() {
        assertThatThrownBy(() -> dataSource.logistics("ERROR-500"))
                .isInstanceOf(FeignException.class);
    }

    @Test
    void should_throw_when_downstream_returns_non_success_code() {
        assertThatThrownBy(() -> dataSource.warehouse("NON-ZERO-CODE"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("下游服务返回异常");
    }

    @Test
    void should_throw_when_downstream_times_out() {
        assertThatThrownBy(() -> dataSource.logistics("SLOW"))
                .isInstanceOf(FeignException.class);
    }

    @Test
    void should_throw_when_downstream_returns_unknown_status() {
        assertThatThrownBy(() -> dataSource.logistics("BAD-STATUS"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("未知状态")
                .hasMessageContaining("UNKNOWN_STATE");
    }

    // ---------- 本地 stub ----------

    private static void handle(HttpExchange exchange) throws IOException {
        String[] parts = exchange.getRequestURI().getPath().split("/");
        String resource = parts.length > 1 ? parts[1] : "";
        String orderNo = parts.length > 2 ? parts[parts.length - 1] : "";

        if ("SLOW".equals(orderNo)) {
            sleep(1500);
        }
        if ("ERROR-500".equals(orderNo)) {
            respond(exchange, 500, "{\"code\":50000,\"message\":\"下游异常\"}");
            return;
        }
        if ("ROUTE-404".equals(orderNo)) {
            respond(exchange, 404, ROUTE_404_BODY);
            return;
        }
        if ("MISSING".equals(orderNo)) {
            respond(exchange, 404, BUSINESS_404_BODY);
            return;
        }
        if ("NON-ZERO-CODE".equals(orderNo)) {
            respond(exchange, 200, "{\"code\":40001,\"message\":\"参数错误\",\"data\":null}");
            return;
        }
        if ("BAD-STATUS".equals(orderNo)) {
            respond(exchange, 200, "{\"code\":0,\"message\":\"OK\",\"data\":{\"orderNo\":\""
                    + orderNo + "\",\"status\":\"UNKNOWN_STATE\"}}");
            return;
        }
        respond(exchange, 200, successBody(resource, orderNo));
    }

    private static String successBody(String resource, String orderNo) {
        return switch (resource) {
            case "shipments" -> "{\"code\":0,\"message\":\"OK\",\"data\":{\"orderNo\":\"" + orderNo
                    + "\",\"trackingNo\":\"SF100\",\"status\":\"IN_TRANSIT\","
                    + "\"lastNode\":\"苏州中转场\",\"updatedAt\":\"2026-12-25T10:00:00\"}}";
            case "warehouse-operations" -> "{\"code\":0,\"message\":\"OK\",\"data\":{\"orderNo\":\"" + orderNo
                    + "\",\"warehouseId\":1,\"status\":\"PENDING_INBOUND\","
                    + "\"updatedAt\":\"2026-12-25T10:00:00\"}}";
            case "supplier-fulfillments" -> "{\"code\":0,\"message\":\"OK\",\"data\":{\"orderNo\":\"" + orderNo
                    + "\",\"supplierCode\":\"SUP-1\",\"supplierName\":\"测试供应商\","
                    + "\"status\":\"NORMAL\",\"lastResponseAt\":\"2026-12-25T10:00:00\"}}";
            case "purchase-orders" -> "{\"code\":0,\"message\":\"OK\",\"data\":{\"orderNo\":\"" + orderNo
                    + "\",\"supplierName\":\"测试供应商\",\"status\":\"SUBMITTED\"}}";
            default -> "{\"code\":40004,\"message\":\"未知资源\",\"data\":null}";
        };
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
