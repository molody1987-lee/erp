package com.example.erp.application.order.command;

import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.domain.order.repository.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 发货销售订单：已支付 -> 已发货。
 */
@Component
@RequiredArgsConstructor
public class ShipSalesOrderHandler {

    private final SalesOrderRepository repository;

    @Transactional
    public void handle(ShipSalesOrderCommand command) {
        SalesOrderEntity order = repository.findById(command.id())
                .orElseThrow(() -> new SalesOrderNotFoundException("销售订单不存在：" + command.id()));
        order.ship(command.operatorId());
        repository.save(order);
    }
}
