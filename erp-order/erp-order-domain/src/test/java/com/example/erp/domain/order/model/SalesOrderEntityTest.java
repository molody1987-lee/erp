package com.example.erp.domain.order.model;

import com.example.erp.domain.order.exception.SalesOrderStatusException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 销售订单聚合状态机测试。
 *
 * 覆盖：每个合法流转的目标状态与审计字段，以及非法流转矩阵
 * （跳级 / 回退 / 重复操作 / 终态操作）。
 */
class SalesOrderEntityTest {

    private static final Long OPERATOR = 99L;

    private static List<SalesOrderItem> items() {
        return List.of(
                new SalesOrderItem(1L, "商品A", new BigDecimal("2"), new BigDecimal("10.00")),
                new SalesOrderItem(2L, "商品B", new BigDecimal("3"), new BigDecimal("5.00")));
    }

    private static SalesOrderEntity orderWithStatus(SalesOrderStatus status) {
        return SalesOrderEntity.reconstruct(
                1L, "SO20261112000001", 100L, "客户A", 10L, null, status,
                items(), new BigDecimal("35.00"),
                null, null,
                null, null,
                null, null,
                null, null,
                null, null,
                LocalDateTime.of(2026, 11, 12, 10, 0),
                LocalDateTime.of(2026, 11, 12, 10, 0),
                0);
    }

    @Nested
    @DisplayName("创建")
    class Create {

        @Test
        @DisplayName("创建成功：初始状态为 CREATED 并计算总金额")
        void create_should_init_as_created_with_total_amount() {
            SalesOrderEntity order = SalesOrderEntity.create(
                    "SO20261112000001", 100L, "客户A", 10L, items());

            assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.CREATED);
            assertThat(order.getTotalAmount()).isEqualByComparingTo(new BigDecimal("35.00"));
            assertThat(order.getItems()).hasSize(2);
            assertThat(order.getVersion()).isZero();
        }

        @Test
        @DisplayName("创建校验：单号/客户名称/仓库为空或明细为空时拒绝")
        void create_should_reject_invalid_input() {
            assertThatThrownBy(() -> SalesOrderEntity.create(null, 100L, "客户A", 10L, items()))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> SalesOrderEntity.create("SO1", 100L, " ", 10L, items()))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> SalesOrderEntity.create("SO1", 100L, "客户A", null, items()))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> SalesOrderEntity.create("SO1", 100L, "客户A", 10L, List.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("修改")
    class Modify {

        @Test
        @DisplayName("创建状态允许修改并重算金额")
        void modify_should_update_created_order() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.CREATED);

            order.modify(200L, "客户B", 20L, List.of(
                    new SalesOrderItem(3L, "商品C", new BigDecimal("4"), new BigDecimal("6.00"))));

            assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.CREATED);
            assertThat(order.getCustomerName()).isEqualTo("客户B");
            assertThat(order.getTotalAmount()).isEqualByComparingTo(new BigDecimal("24.00"));
        }

        @Test
        @DisplayName("非创建状态拒绝修改")
        void modify_should_reject_non_created_order() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.PENDING_PAYMENT);

            assertThatThrownBy(() -> order.modify(200L, "客户B", 20L, items()))
                    .isInstanceOf(SalesOrderStatusException.class)
                    .hasMessageContaining("只有创建状态");
        }
    }

    @Nested
    @DisplayName("提交：CREATED -> PENDING_PAYMENT")
    class Submit {

        @Test
        @DisplayName("提交成功：进入待支付并记录提交人与时间")
        void submit_should_transit_to_pending_payment_with_audit() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.CREATED);

            order.submit(OPERATOR);

            assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.PENDING_PAYMENT);
            assertThat(order.getSubmitBy()).isEqualTo(OPERATOR);
            assertThat(order.getSubmitAt()).isNotNull();
        }

        @Test
        @DisplayName("重复提交被拒绝")
        void submit_should_reject_repeat() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.PENDING_PAYMENT);

            assertThatThrownBy(() -> order.submit(OPERATOR))
                    .isInstanceOf(SalesOrderStatusException.class);
        }
    }

    @Nested
    @DisplayName("标记已支付：PENDING_PAYMENT -> PAID")
    class Pay {

        @Test
        @DisplayName("支付成功：进入已支付并记录支付人与时间")
        void pay_should_transit_to_paid_with_audit() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.PENDING_PAYMENT);

            order.pay(OPERATOR);

            assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.PAID);
            assertThat(order.getPayBy()).isEqualTo(OPERATOR);
            assertThat(order.getPayAt()).isNotNull();
        }

        @Test
        @DisplayName("跳级支付被拒绝：创建状态不可直接支付")
        void pay_should_reject_created_order() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.CREATED);

            assertThatThrownBy(() -> order.pay(OPERATOR))
                    .isInstanceOf(SalesOrderStatusException.class)
                    .hasMessageContaining("待支付");
        }

        @Test
        @DisplayName("重复支付被拒绝")
        void pay_should_reject_paid_order() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.PAID);

            assertThatThrownBy(() -> order.pay(OPERATOR))
                    .isInstanceOf(SalesOrderStatusException.class);
        }
    }

    @Nested
    @DisplayName("发货：PAID -> SHIPPED")
    class Ship {

        @Test
        @DisplayName("发货成功：进入已发货并记录操作人与时间")
        void ship_should_transit_to_shipped_with_audit() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.PAID);

            order.ship(OPERATOR);

            assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.SHIPPED);
            assertThat(order.getShipBy()).isEqualTo(OPERATOR);
            assertThat(order.getShipAt()).isNotNull();
        }

        @Test
        @DisplayName("未支付订单发货被拒绝")
        void ship_should_reject_pending_payment_order() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.PENDING_PAYMENT);

            assertThatThrownBy(() -> order.ship(OPERATOR))
                    .isInstanceOf(SalesOrderStatusException.class)
                    .hasMessageContaining("已支付");
        }
    }

    @Nested
    @DisplayName("签收：SHIPPED -> SIGNED")
    class Sign {

        @Test
        @DisplayName("签收成功：进入已签收并记录操作人与时间")
        void sign_should_transit_to_signed_with_audit() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.SHIPPED);

            order.sign(OPERATOR);

            assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.SIGNED);
            assertThat(order.getSignBy()).isEqualTo(OPERATOR);
            assertThat(order.getSignAt()).isNotNull();
        }

        @Test
        @DisplayName("未发货订单签收被拒绝")
        void sign_should_reject_paid_order() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.PAID);

            assertThatThrownBy(() -> order.sign(OPERATOR))
                    .isInstanceOf(SalesOrderStatusException.class)
                    .hasMessageContaining("已发货");
        }

        @Test
        @DisplayName("终态已签收不可再流转")
        void sign_should_reject_signed_order() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.SIGNED);

            assertThatThrownBy(() -> order.sign(OPERATOR))
                    .isInstanceOf(SalesOrderStatusException.class);
        }
    }

    @Nested
    @DisplayName("取消：CREATED / PENDING_PAYMENT / PAID -> CANCELLED")
    class Cancel {

        @Test
        @DisplayName("创建状态可取消")
        void cancel_should_allow_created() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.CREATED);

            order.cancel(OPERATOR);

            assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.CANCELLED);
            assertThat(order.getCancelBy()).isEqualTo(OPERATOR);
            assertThat(order.getCancelAt()).isNotNull();
        }

        @Test
        @DisplayName("待支付状态可取消")
        void cancel_should_allow_pending_payment() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.PENDING_PAYMENT);

            order.cancel(OPERATOR);

            assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.CANCELLED);
        }

        @Test
        @DisplayName("已支付状态可取消")
        void cancel_should_allow_paid() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.PAID);

            order.cancel(OPERATOR);

            assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.CANCELLED);
        }

        @Test
        @DisplayName("已发货订单不可取消")
        void cancel_should_reject_shipped() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.SHIPPED);

            assertThatThrownBy(() -> order.cancel(OPERATOR))
                    .isInstanceOf(SalesOrderStatusException.class)
                    .hasMessageContaining("不能取消");
        }

        @Test
        @DisplayName("已签收订单不可取消")
        void cancel_should_reject_signed() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.SIGNED);

            assertThatThrownBy(() -> order.cancel(OPERATOR))
                    .isInstanceOf(SalesOrderStatusException.class);
        }

        @Test
        @DisplayName("重复取消被拒绝")
        void cancel_should_reject_repeat() {
            SalesOrderEntity order = orderWithStatus(SalesOrderStatus.CANCELLED);

            assertThatThrownBy(() -> order.cancel(OPERATOR))
                    .isInstanceOf(SalesOrderStatusException.class)
                    .hasMessageContaining("重复取消");
        }
    }

    @Nested
    @DisplayName("删除")
    class Delete {

        @Test
        @DisplayName("仅创建状态可删除")
        void delete_should_allow_created_only() {
            assertThatThrownBy(() -> orderWithStatus(SalesOrderStatus.PENDING_PAYMENT).delete())
                    .isInstanceOf(SalesOrderStatusException.class);
            assertThatThrownBy(() -> orderWithStatus(SalesOrderStatus.PAID).delete())
                    .isInstanceOf(SalesOrderStatusException.class);
            assertThatThrownBy(() -> orderWithStatus(SalesOrderStatus.CANCELLED).delete())
                    .isInstanceOf(SalesOrderStatusException.class);

            // CREATED 不抛异常
            orderWithStatus(SalesOrderStatus.CREATED).delete();
        }
    }

    @Test
    @DisplayName("全链路：创建 -> 待支付 -> 已支付 -> 已发货 -> 已签收")
    void happy_path_should_reach_signed() {
        SalesOrderEntity order = SalesOrderEntity.create(
                "SO20261112000001", 100L, "客户A", 10L, items());

        order.submit(1L);
        assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.PENDING_PAYMENT);

        order.pay(2L);
        assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.PAID);

        order.ship(3L);
        assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.SHIPPED);

        order.sign(4L);
        assertThat(order.getStatus()).isEqualTo(SalesOrderStatus.SIGNED);
    }
}
