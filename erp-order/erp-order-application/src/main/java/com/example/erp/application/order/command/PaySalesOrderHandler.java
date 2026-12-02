package com.example.erp.application.order.command;

import com.example.erp.application.order.port.InventoryPort;
import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import com.example.erp.domain.order.exception.SalesOrderStatusException;
import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.domain.order.model.SalesOrderStatus;
import com.example.erp.domain.order.repository.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 标记销售订单已支付。
 *
 * 编排：先通过库存端口锁定库存（Inventory-first，事务外）→ 成功后再在本地事务内标记已支付。
 * 如果库存锁定失败，订单状态不变（仍在 PENDING_PAYMENT），用户可以重试。
 *
 * 事务边界：远程调用不进入本地事务（AGENTS §6.3）；本地写库由
 * {@link PaySalesOrderTransaction} 在独立事务中完成。
 * 如果 inventory 锁定成功但本地支付落库失败，reservation 会在 expire_at 超时后由定时任务自动释放。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaySalesOrderHandler {

    private final SalesOrderRepository repository;
    private final InventoryPort inventoryPort;
    private final PaySalesOrderTransaction transaction;

    public void handle(PaySalesOrderCommand command) {
        SalesOrderEntity order = repository.findById(command.id())
                .orElseThrow(() -> new SalesOrderNotFoundException("销售订单不存在：" + command.id()));

        // === 0. 状态预检：非待支付直接 409，不触碰库存（事务内守卫保留作并发兜底） ===
        if (order.getStatus() != SalesOrderStatus.PENDING_PAYMENT) {
            throw new SalesOrderStatusException("只有待支付状态的销售订单才能标记已支付");
        }

        // === 1. 事务外锁定库存 ===
        List<InventoryPort.ReservationItem> items = order.getItems().stream()
                .map(i -> new InventoryPort.ReservationItem(
                        i.getProductId(), i.getProductName(), i.getQuantity()))
                .toList();

        String reservationNo = inventoryPort.reserve(new InventoryPort.ReservationRequest(
                "SALES_ORDER",
                order.getId(),
                order.getOrderNo(),
                order.getWarehouseId(),
                command.operatorId(),
                items));

        // === 2. 事务内标记已支付（状态守卫由聚合自身保证） ===
        String orderNo = transaction.pay(command.id(), reservationNo, command.operatorId());

        log.info("销售订单标记已支付成功：orderNo={}, reservationNo={}", orderNo, reservationNo);
    }
}
