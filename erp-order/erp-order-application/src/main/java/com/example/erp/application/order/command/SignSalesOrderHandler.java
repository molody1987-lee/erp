package com.example.erp.application.order.command;

import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.domain.order.repository.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 签收销售订单：已发货 -> 已签收（终态）。
 */
@Component
@RequiredArgsConstructor
public class SignSalesOrderHandler {

    private final SalesOrderRepository repository;

    @Transactional
    public void handle(SignSalesOrderCommand command) {
        SalesOrderEntity order = repository.findById(command.id())
                .orElseThrow(() -> new SalesOrderNotFoundException("销售订单不存在：" + command.id()));
        order.sign(command.operatorId());
        repository.save(order);
    }
}
