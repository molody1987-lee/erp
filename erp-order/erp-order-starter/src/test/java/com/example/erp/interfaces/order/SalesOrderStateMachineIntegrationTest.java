package com.example.erp.interfaces.order;

import com.example.erp.application.order.port.InventoryPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 销售订单状态机接口集成测试（真实 MySQL + MockMvc；库存端口 mock）。
 *
 * 覆盖状态流转矩阵：合法流转 200、非法流转 409、订单不存在 404。
 * 测试方法内事务回滚，不污染数据库。
 */
@Tag("integration")
class SalesOrderStateMachineIntegrationTest extends SalesOrderApiTestSupport {

    // ---------- 用例 ----------

    @Test
    @DisplayName("创建成功：201，初始状态为 CREATED")
    void create_should_init_with_created() throws Exception {
        long id = createOrder();
        assertStatus(id, "CREATED");
    }

    @Test
    @DisplayName("全链路：CREATED → PENDING_PAYMENT → PAID → SHIPPED → SIGNED，含审计字段")
    void happy_path_should_reach_signed_with_audit_fields() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-IT-001");
        long id = createOrder();

        postTransition(id, "submit", status().isOk());
        assertStatus(id, "PENDING_PAYMENT");

        postTransition(id, "pay", status().isOk());
        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.payBy").value(99))
                .andExpect(jsonPath("$.data.payAt").isNotEmpty());

        postTransition(id, "ship", status().isOk());
        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SHIPPED"))
                .andExpect(jsonPath("$.data.shipBy").value(99));

        postTransition(id, "sign", status().isOk());
        mockMvc.perform(get("/api/sales-orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SIGNED"))
                .andExpect(jsonPath("$.data.signBy").value(99));
    }

    @Test
    @DisplayName("非法流转矩阵：跳级/重复/终态操作均返回 409，状态不变")
    void illegal_transitions_should_return_409() throws Exception {
        when(inventoryPort.reserve(any())).thenReturn("RES-IT-002");
        long id = createOrder();

        // 创建状态：跳级支付/发货/签收
        postTransition(id, "pay", status().isConflict());
        postTransition(id, "ship", status().isConflict());
        postTransition(id, "sign", status().isConflict());
        assertStatus(id, "CREATED");

        // 重复提交
        postTransition(id, "submit", status().isOk());
        postTransition(id, "submit", status().isConflict());
        // 待支付：跳级发货/签收
        postTransition(id, "ship", status().isConflict());
        postTransition(id, "sign", status().isConflict());
        assertStatus(id, "PENDING_PAYMENT");

        // 重复支付；已支付：跳级签收
        postTransition(id, "pay", status().isOk());
        postTransition(id, "pay", status().isConflict());
        postTransition(id, "sign", status().isConflict());
        assertStatus(id, "PAID");

        // 重复发货
        postTransition(id, "ship", status().isOk());
        postTransition(id, "ship", status().isConflict());
        assertStatus(id, "SHIPPED");

        // 重复签收；终态签收后取消被拒
        postTransition(id, "sign", status().isOk());
        postTransition(id, "sign", status().isConflict());
        postTransition(id, "cancel", status().isConflict());
        assertStatus(id, "SIGNED");
    }

    @Test
    @DisplayName("取消分支：创建/待支付/已支付可取消；已支付取消释放库存预留")
    void cancel_should_work_for_created_pending_paid_and_release_reservation() throws Exception {
        // 创建状态取消（无预留）
        long c1 = createOrder();
        postTransition(c1, "cancel", status().isOk());
        assertStatus(c1, "CANCELLED");
        postTransition(c1, "cancel", status().isConflict());

        // 待支付状态取消（无预留）
        long c2 = createOrder();
        postTransition(c2, "submit", status().isOk());
        postTransition(c2, "cancel", status().isOk());
        assertStatus(c2, "CANCELLED");

        // 已支付状态取消（释放预留）
        when(inventoryPort.reserve(any())).thenReturn("RES-IT-003");
        long c3 = createOrder();
        postTransition(c3, "submit", status().isOk());
        postTransition(c3, "pay", status().isOk());
        postTransition(c3, "cancel", status().isOk());
        assertStatus(c3, "CANCELLED");
        verify(inventoryPort).release(eq("RES-IT-003"), any(InventoryPort.ReleaseRequest.class));
    }

    @Test
    @DisplayName("删除：仅创建状态可删除（204），其他状态 409")
    void delete_should_only_allow_created() throws Exception {
        long d1 = createOrder();
        mockMvc.perform(delete("/api/sales-orders/{id}", d1))
                .andExpect(status().isNoContent());

        long d2 = createOrder();
        postTransition(d2, "submit", status().isOk());
        mockMvc.perform(delete("/api/sales-orders/{id}", d2))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("订单不存在：查询与流转均返回 404")
    void missing_order_should_return_404() throws Exception {
        mockMvc.perform(get("/api/sales-orders/999999"))
                .andExpect(status().isNotFound());
        postTransition(999999L, "submit", status().isNotFound());
        postTransition(999999L, "pay", status().isNotFound());
        postTransition(999999L, "ship", status().isNotFound());
        postTransition(999999L, "sign", status().isNotFound());
        postTransition(999999L, "cancel", status().isNotFound());
    }
}
