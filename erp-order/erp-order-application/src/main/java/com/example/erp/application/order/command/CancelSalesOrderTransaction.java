package com.example.erp.application.order.command;

import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.domain.order.repository.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 取消订单的本地事务边界。
 *
 * 独立 Bean 的原因：库存释放是远程调用，不能与本地写库共处一个事务（AGENTS §6.3）；
 * 同时避免在 {@link CancelSalesOrderHandler} 内部自调用导致 @Transactional 代理失效（AGENTS §6.4）。
 */
@Component
@RequiredArgsConstructor
public class CancelSalesOrderTransaction {

    private final SalesOrderRepository repository;

    /**
     * 在事务内取消订单，返回取消前的库存锁定单号（可能为 null）。
     */
    @Transactional
    public String cancel(Long orderId, Long operatorId) {
        SalesOrderEntity order = repository.findById(orderId)
                .orElseThrow(() -> new SalesOrderNotFoundException("销售订单不存在：" + orderId));

        String reservationNo = order.getReservationNo();
        order.cancel(operatorId);
        repository.save(order);
        return reservationNo;
    }
}
