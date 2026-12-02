package com.example.erp.application.order.command;

import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.domain.order.repository.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 标记已支付的本地事务边界。
 *
 * 独立 Bean 的原因：库存锁定是远程调用，不能与本地写库共处一个事务（AGENTS §6.3）；
 * 同时避免在 {@link PaySalesOrderHandler} 内部自调用导致 @Transactional 代理失效（AGENTS §6.4）。
 */
@Component
@RequiredArgsConstructor
public class PaySalesOrderTransaction {

    private final SalesOrderRepository repository;

    /**
     * 在事务内重新加载聚合并标记已支付，返回订单号。
     */
    @Transactional
    public String pay(Long orderId, String reservationNo, Long operatorId) {
        SalesOrderEntity order = repository.findById(orderId)
                .orElseThrow(() -> new SalesOrderNotFoundException("销售订单不存在：" + orderId));

        order.setReservationNo(reservationNo);
        order.pay(operatorId);
        repository.save(order);
        return order.getOrderNo();
    }
}
