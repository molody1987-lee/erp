package com.example.erp.application.order.command;

import com.example.erp.domain.order.exception.SalesOrderNotFoundException;
import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.domain.order.model.SalesOrderItem;
import com.example.erp.domain.order.repository.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ModifySalesOrderHandler {

    private final SalesOrderRepository repository;

    @Transactional
    public void handle(ModifySalesOrderCommand command) {
        SalesOrderEntity order = repository.findById(command.id())
                .orElseThrow(() -> new SalesOrderNotFoundException("销售订单不存在：" + command.id()));

        List<SalesOrderItem> items = command.items().stream()
                .map(c -> new SalesOrderItem(c.productId(), c.productName(), c.quantity(), c.unitPrice()))
                .toList();

        order.modify(command.customerId(), command.customerName(), command.warehouseId(), items);
        repository.save(order);
    }
}
