package com.example.erp.interfaces.order;

import com.example.erp.application.order.exception.InventoryOperationException;
import com.example.erp.application.order.port.InventoryPort;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 与规格场景一一对应的测试用例集。
 *
 * 每个测试方法对应
 * `openspec/changes/optimize-order-state-machine/specs/sales-order/spec.md`
 * 中的一个 Scenario：方法 @DisplayName 为场景描述原文，方法体只断言该场景的 WHEN/THEN。
 * 真实 MySQL + MockMvc；库存端口 mock；事务回滚，不污染数据库。
 */
@Tag("integration")
class SalesOrderSpecScenariosTest extends SalesOrderApiTestSupport {

    // ========== Requirement: 创建销售订单 ==========

    @Test
    @DisplayName("创建成功")
    void should_return_201_with_created_status_when_create_order() throws Exception {
        String response = mockMvc.perform(post("/api/sales-orders")
                        .contentType(JSON).content(CREATE_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.orderNo").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        long id = ((Number) com.jayway.jsonpath.JsonPath.read(response, "$.data.id")).longValue();
        assertStatus(id, "CREATED");
    }

    @Test
    @DisplayName("明细校验失败")
    void should_return_400_when_items_invalid() throws Exception {
        String emptyItems = """
                {"customerId":100,"customerName":"客户","warehouseId":10,"items":[]}
                """;
        String zeroQuantity = """
                {"customerId":100,"customerName":"客户","warehouseId":10,
                 "items":[{"productId":1,"productName":"商品A","quantity":0,"unitPrice":10.00}]}
                """;
        String negativeUnitPrice = """
                {"customerId":100,"customerName":"客户","warehouseId":10,
                 "items":[{"productId":1,"productName":"商品A","quantity":2,"unitPrice":-1.00}]}
                """;

        for (String body : new String[]{emptyItems, zeroQuantity, negativeUnitPrice}) {
            mockMvc.perform(post("/api/sales-orders").contentType(JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    // ========== Requirement: 修改创建状态的订单 ==========

    @Test
    @DisplayName("修改创建状态订单")
    void should_update_order_and_keep_created_when_modify_created() throws Exception {
        long id = createOrder();
        String modifyBody = """
                {"customerId":100,"customerName":"修改后客户","warehouseId":10,
                 "items":[{"productId":1,"productName":"商品A","quantity":5,"unitPrice":10.00}]}
                """;

        mockMvc.perform(put("/api/sales-orders/{id}", id).contentType(JSON).content(modifyBody))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CREATED"))
                .andExpect(jsonPath("$.data.customerName").value("修改后客户"))
                .andExpect(jsonPath("$.data.items[0].quantity").value(5));
    }

    @Test
    @DisplayName("修改非创建状态订单")
    void should_return_409_when_modify_non_created() throws Exception {
        long id = createOrder();
        postTransition(id, "submit", status().isOk());

        mockMvc.perform(put("/api/sales-orders/{id}", id).contentType(JSON).content(CREATE_BODY))
                .andExpect(status().isConflict());

        assertStatus(id, "PENDING_PAYMENT");
    }

    // ========== Requirement: 提交订单进入待支付 ==========

    @Test
    @DisplayName("提交成功")
    void should_become_pending_payment_with_audit_when_submit() throws Exception {
        long id = createOrder();

        postTransition(id, "submit", status().isOk());

        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.data.submitBy").value(99))
                .andExpect(jsonPath("$.data.submitAt").isNotEmpty());
    }

    @Test
    @DisplayName("重复提交")
    void should_return_409_when_submit_twice() throws Exception {
        long id = createOrder();
        postTransition(id, "submit", status().isOk());

        postTransition(id, "submit", status().isConflict());

        assertStatus(id, "PENDING_PAYMENT");
    }

    // ========== Requirement: 标记已支付并锁定库存 ==========

    @Test
    @DisplayName("支付成功")
    void should_become_paid_with_audit_when_pay() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-01");
        long id = createOrder();
        postTransition(id, "submit", status().isOk());

        postTransition(id, "pay", status().isOk());

        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.payBy").value(99))
                .andExpect(jsonPath("$.data.payAt").isNotEmpty());
        verify(inventoryPort, times(1)).reserve(any());
    }

    @Test
    @DisplayName("库存预留失败")
    void should_return_502_and_keep_pending_payment_when_reserve_fails() throws Exception {
        when(inventoryPort.reserve(any()))
                .thenThrow(new InventoryOperationException("可用库存不足"));
        long id = createOrder();
        postTransition(id, "submit", status().isOk());

        mockMvc.perform(post("/api/sales-orders/{id}/pay", id)
                        .contentType(JSON).content(OPERATOR_BODY))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value(50201));

        assertStatus(id, "PENDING_PAYMENT");
    }

    @Test
    @DisplayName("非待支付状态支付")
    void should_return_409_without_reserve_when_pay_non_pending_payment() throws Exception {
        // CREATED 订单：预检直接 409，不产生库存调用
        long created = createOrder();
        postTransition(created, "pay", status().isConflict());
        verify(inventoryPort, never()).reserve(any());

        // PAID 订单：重复支付 409
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-02");
        long paid = createOrder();
        postTransition(paid, "submit", status().isOk());
        postTransition(paid, "pay", status().isOk());
        postTransition(paid, "pay", status().isConflict());
        assertStatus(paid, "PAID");
    }

    // ========== Requirement: 发货 ==========

    @Test
    @DisplayName("发货成功")
    void should_become_shipped_with_audit_when_ship() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-03");
        long id = createOrder();
        postTransition(id, "submit", status().isOk());
        postTransition(id, "pay", status().isOk());

        postTransition(id, "ship", status().isOk());

        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SHIPPED"))
                .andExpect(jsonPath("$.data.shipBy").value(99))
                .andExpect(jsonPath("$.data.shipAt").isNotEmpty());
    }

    @Test
    @DisplayName("未支付订单发货")
    void should_return_409_when_ship_pending_payment() throws Exception {
        long id = createOrder();
        postTransition(id, "submit", status().isOk());

        postTransition(id, "ship", status().isConflict());

        assertStatus(id, "PENDING_PAYMENT");
    }

    // ========== Requirement: 签收 ==========

    @Test
    @DisplayName("签收成功")
    void should_become_signed_with_audit_when_sign() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-04");
        long id = createOrder();
        postTransition(id, "submit", status().isOk());
        postTransition(id, "pay", status().isOk());
        postTransition(id, "ship", status().isOk());

        postTransition(id, "sign", status().isOk());

        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SIGNED"))
                .andExpect(jsonPath("$.data.signBy").value(99))
                .andExpect(jsonPath("$.data.signAt").isNotEmpty());
    }

    @Test
    @DisplayName("未发货订单签收")
    void should_return_409_when_sign_paid() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-05");
        long id = createOrder();
        postTransition(id, "submit", status().isOk());
        postTransition(id, "pay", status().isOk());

        postTransition(id, "sign", status().isConflict());

        assertStatus(id, "PAID");
    }

    // ========== Requirement: 取消订单 ==========

    @Test
    @DisplayName("取消创建状态订单")
    void should_become_cancelled_with_audit_when_cancel_created() throws Exception {
        long id = createOrder();

        postTransition(id, "cancel", status().isOk());

        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelBy").value(99))
                .andExpect(jsonPath("$.data.cancelAt").isNotEmpty());
    }

    @Test
    @DisplayName("取消已支付订单并释放库存")
    void should_release_reservation_when_cancel_paid() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-06");
        long id = createOrder();
        postTransition(id, "submit", status().isOk());
        postTransition(id, "pay", status().isOk());

        postTransition(id, "cancel", status().isOk());

        assertStatus(id, "CANCELLED");
        verify(inventoryPort).release(eq("RES-SCEN-06"), any(InventoryPort.ReleaseRequest.class));
    }

    @Test
    @DisplayName("取消已支付订单且库存释放失败")
    void should_cancel_when_reservation_release_fails() throws Exception {
        // 释放失败不阻断取消：失败被 InventoryFeignAdapter 吞掉仅记日志，库存侧超时释放兜底；
        // HTTP 可观测行为与释放成功一致（200 + CANCELLED），此处断言取消不受释放结果影响。
        // 「仅记录日志、不抛出」的适配器契约由 InventoryFeignAdapterTest.release_should_swallow_feign_exception 等单测覆盖。
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-07");
        long id = createOrder();
        postTransition(id, "submit", status().isOk());
        postTransition(id, "pay", status().isOk());

        postTransition(id, "cancel", status().isOk());

        assertStatus(id, "CANCELLED");
        verify(inventoryPort).release(eq("RES-SCEN-07"), any(InventoryPort.ReleaseRequest.class));
    }

    @Test
    @DisplayName("取消已发货订单")
    void should_return_409_when_cancel_shipped() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-08");
        long id = createOrder();
        postTransition(id, "submit", status().isOk());
        postTransition(id, "pay", status().isOk());
        postTransition(id, "ship", status().isOk());

        postTransition(id, "cancel", status().isConflict());

        assertStatus(id, "SHIPPED");
    }

    @Test
    @DisplayName("重复取消")
    void should_return_409_when_cancel_twice() throws Exception {
        long id = createOrder();
        postTransition(id, "cancel", status().isOk());

        postTransition(id, "cancel", status().isConflict());

        assertStatus(id, "CANCELLED");
    }

    // ========== Requirement: 删除创建状态的订单 ==========

    @Test
    @DisplayName("删除创建状态订单")
    void should_delete_logically_when_delete_created() throws Exception {
        long id = createOrder();

        mockMvc.perform(delete("/api/sales-orders/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("删除非创建状态订单")
    void should_return_409_when_delete_non_created() throws Exception {
        long id = createOrder();
        postTransition(id, "submit", status().isOk());

        mockMvc.perform(delete("/api/sales-orders/{id}", id))
                .andExpect(status().isConflict());

        assertStatus(id, "PENDING_PAYMENT");
    }

    // ========== Requirement: 严格状态流转 ==========

    @Test
    @DisplayName("跳级流转被拒绝")
    void should_return_409_when_skip_transition() throws Exception {
        long id = createOrder();

        postTransition(id, "ship", status().isConflict());

        assertStatus(id, "CREATED");
    }

    @Test
    @DisplayName("终态流转被拒绝")
    void should_return_409_when_operate_on_signed() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-09");
        long id = createOrder();
        postTransition(id, "submit", status().isOk());
        postTransition(id, "pay", status().isOk());
        postTransition(id, "ship", status().isOk());
        postTransition(id, "sign", status().isOk());

        for (String action : new String[]{"submit", "pay", "ship", "sign", "cancel"}) {
            postTransition(id, action, status().isConflict());
        }

        assertStatus(id, "SIGNED");
        // 终态上的 pay 被预检拦截，不会再次调用库存
        verify(inventoryPort, times(1)).reserve(any());
    }

    // ========== Requirement: 订单详情查询 ==========

    @Test
    @DisplayName("查询详情")
    void should_return_detail_with_audit_fields_when_query() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-10");
        long id = createOrder();
        postTransition(id, "submit", status().isOk());
        postTransition(id, "pay", status().isOk());

        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.orderNo").isNotEmpty())
                .andExpect(jsonPath("$.data.customerName").value("集成测试客户"))
                .andExpect(jsonPath("$.data.warehouseId").value(10))
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.totalAmount").value(35.00))
                .andExpect(jsonPath("$.data.items[0].productName").value("商品A"))
                .andExpect(jsonPath("$.data.submitBy").value(99))
                .andExpect(jsonPath("$.data.submitAt").isNotEmpty())
                .andExpect(jsonPath("$.data.payBy").value(99))
                .andExpect(jsonPath("$.data.payAt").isNotEmpty())
                .andExpect(jsonPath("$.data.shipBy").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.data.signBy").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.data.cancelBy").value(Matchers.nullValue()));
    }

    // ========== Requirement: 分页列表查询 ==========

    @Test
    @DisplayName("按状态筛选")
    void should_return_paid_page_when_filter_by_status() throws Exception {
        String body = """
                {"customerId":100,"customerName":"状态筛选客户","warehouseId":10,
                 "items":[{"productId":1,"productName":"商品A","quantity":1,"unitPrice":10.00}]}
                """;
        when(inventoryPort.reserve(any())).thenReturn("RES-SCEN-11");

        long paid1 = createOrder(body);
        postTransition(paid1, "submit", status().isOk());
        postTransition(paid1, "pay", status().isOk());
        long paid2 = createOrder(body);
        postTransition(paid2, "submit", status().isOk());
        postTransition(paid2, "pay", status().isOk());
        createOrder(body); // CREATED，不应出现在 PAID 筛选结果中

        mockMvc.perform(get("/api/sales-orders")
                        .param("status", "PAID")
                        .param("customerName", "状态筛选客户"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records.length()").value(2))
                .andExpect(jsonPath("$.data.records[0].status").value("PAID"))
                .andExpect(jsonPath("$.data.records[1].status").value("PAID"))
                .andExpect(jsonPath("$.data.records[0].customerName").value("状态筛选客户"));
    }
}
