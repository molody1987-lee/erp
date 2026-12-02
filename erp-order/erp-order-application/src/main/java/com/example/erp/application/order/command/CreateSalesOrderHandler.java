package com.example.erp.application.order.command;

import com.example.erp.application.order.OrderNoGenerator;
import com.example.erp.application.order.result.CreateSalesOrderResult;
import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.domain.order.model.SalesOrderItem;
import com.example.erp.domain.order.repository.SalesOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CreateSalesOrderHandler {

    private final SalesOrderRepository repository;
    private final OrderNoGenerator orderNoGenerator;

    @Transactional
    public CreateSalesOrderResult handle(CreateSalesOrderCommand command) {
        List<SalesOrderItem> items = command.items().stream()
                .map(c -> new SalesOrderItem(c.productId(), c.productName(), c.quantity(), c.unitPrice()))
                .toList();

        SalesOrderEntity order = SalesOrderEntity.create(
                orderNoGenerator.next(),
                command.customerId(),
                command.customerName(),
                command.warehouseId(),
                items);

        Long id = repository.save(order);
        return new CreateSalesOrderResult(id, order.getOrderNo());
    }
}
