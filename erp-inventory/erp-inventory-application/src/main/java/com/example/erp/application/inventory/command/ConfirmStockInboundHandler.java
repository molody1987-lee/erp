package com.example.erp.application.inventory.command;

import com.example.erp.application.inventory.FlowNoGenerator;
import com.example.erp.domain.inventory.exception.StockInboundNotFoundException;
import com.example.erp.domain.inventory.model.StockBalanceEntity;
import com.example.erp.domain.inventory.model.StockFlowChangeType;
import com.example.erp.domain.inventory.model.StockFlowRecord;
import com.example.erp.domain.inventory.model.StockInboundEntity;
import com.example.erp.domain.inventory.model.StockInboundItem;
import com.example.erp.domain.inventory.repository.StockBalanceRepository;
import com.example.erp.domain.inventory.repository.StockFlowRepository;
import com.example.erp.domain.inventory.repository.StockInboundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 确认入库。
 *
 * Handler 编排两个聚合的协作：
 * 1. 加载入库单聚合 → confirm()（状态校验）
 * 2. 按 productId 合并明细数量
 * 3. 遍历每个商品：查找或创建余额聚合 → increase() → 保存 → 写流水
 * 4. 保存入库单
 *
 * 整个过程在同一个事务内，任何一步失败整体回滚。
 * 余额聚合的业务规则（增量必须 > 0）由聚合自身保证。
 */
@Component
@RequiredArgsConstructor
public class ConfirmStockInboundHandler {

    private final StockInboundRepository inboundRepository;
    private final StockBalanceRepository balanceRepository;
    private final StockFlowRepository flowRepository;
    private final FlowNoGenerator flowNoGenerator;

    @Transactional(rollbackFor = Exception.class)
    public void handle(ConfirmStockInboundCommand command) {
        StockInboundEntity inbound = inboundRepository.findById(command.id())
                .orElseThrow(() -> new StockInboundNotFoundException(command.id()));

        inbound.confirm(command.operatorId());

        // 按 productId 合并数量，避免同一商品多行明细导致多次更新同一余额
        Map<Long, BigDecimal> quantityByProduct = inbound.getItems().stream()
                .collect(Collectors.groupingBy(
                        i -> i.getProductId(),
                        Collectors.reducing(BigDecimal.ZERO, StockInboundItem::getQuantity, BigDecimal::add)));

        Long warehouseId = inbound.getWarehouseId();
        for (Map.Entry<Long, BigDecimal> entry : quantityByProduct.entrySet()) {
            Long productId = entry.getKey();
            BigDecimal delta = entry.getValue();

            // 查找或初始化余额
            StockBalanceEntity balance = balanceRepository.findByWarehouseAndProduct(warehouseId, productId)
                    .orElseGet(() -> StockBalanceEntity.createIfAbsent(warehouseId, productId));

            BigDecimal beforeQty = balance.getQuantity();
            BigDecimal beforeLocked = balance.getLocked();

            balance.increase(delta);
            balanceRepository.save(balance);

            BigDecimal afterQty = balance.getQuantity();
            BigDecimal afterLocked = balance.getLocked();

            // 写流水：INCREASE（入库累加）
            flowRepository.save(new StockFlowRecord(
                    flowNoGenerator.next(),
                    warehouseId, productId,
                    StockFlowChangeType.INCREASE,
                    "STOCK_INBOUND", inbound.getId(), inbound.getOrderNo(),
                    beforeQty, beforeLocked,
                    delta, BigDecimal.ZERO,  // increase: quantity += delta, locked 不变
                    afterQty, afterLocked,
                    command.operatorId(),
                    "采购入库确认"
            ));
        }

        inboundRepository.save(inbound);
    }
}
