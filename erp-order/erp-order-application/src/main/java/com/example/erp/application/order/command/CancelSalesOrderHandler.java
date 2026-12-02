package com.example.erp.application.order.command;

import com.example.erp.application.order.port.InventoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 取消销售订单。
 *
 * 编排：先在本地事务内 cancel 订单 → 事务提交后再调 inventory 释放锁定。
 * 库存释放失败不阻断订单取消（有定时任务超时释放兜底），由端口实现记录日志。
 *
 * 事务边界：远程调用不进入本地事务（AGENTS §6.3）；本地写库由
 * {@link CancelSalesOrderTransaction} 在独立事务中完成。
 */
@Component
@RequiredArgsConstructor
public class CancelSalesOrderHandler {

    private final InventoryPort inventoryPort;
    private final CancelSalesOrderTransaction transaction;

    public void handle(CancelSalesOrderCommand command) {
        // 先取消订单（领域状态守卫保证：仅创建/待支付/已支付允许取消），事务外释放库存
        String reservationNo = transaction.cancel(command.id(), command.operatorId());

        // 如果有锁定记录，释放库存
        if (reservationNo != null && !reservationNo.isBlank()) {
            inventoryPort.release(reservationNo,
                    new InventoryPort.ReleaseRequest(command.operatorId(), "ORDER_CANCEL"));
        }
    }
}
