package com.example.erp.application.inventory.command;

import com.example.erp.application.inventory.InboundNoGenerator;
import com.example.erp.application.inventory.result.CreateStockInboundResult;
import com.example.erp.domain.inventory.model.StockInboundEntity;
import com.example.erp.domain.inventory.model.StockInboundItem;
import com.example.erp.domain.inventory.repository.StockInboundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 创建入库单草稿。
 * 只做编排：构造聚合 → 保存 → 返回主键。
 */
@Component
@RequiredArgsConstructor
public class CreateStockInboundHandler {

    private final StockInboundRepository inboundRepository;
    private final InboundNoGenerator inboundNoGenerator;

    @Transactional
    public CreateStockInboundResult handle(CreateStockInboundCommand command) {
        List<StockInboundItem> items = command.items().stream()
                .map(c -> new StockInboundItem(c.productId(), c.productName(), c.quantity(), c.unitPrice()))
                .toList();

        StockInboundEntity inbound = StockInboundEntity.create(
                inboundNoGenerator.next(),
                command.supplierId(), command.supplierName(),
                command.warehouseId(), items, null);

        Long id = inboundRepository.save(inbound);
        return new CreateStockInboundResult(id, inbound.getOrderNo());
    }
}
