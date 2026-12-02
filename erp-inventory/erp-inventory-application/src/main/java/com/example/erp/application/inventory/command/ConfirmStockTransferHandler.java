package com.example.erp.application.inventory.command;

import com.example.erp.application.inventory.FlowNoGenerator;
import com.example.erp.domain.inventory.exception.StockTransferNotFoundException;
import com.example.erp.domain.inventory.model.StockBalanceEntity;
import com.example.erp.domain.inventory.model.StockFlowChangeType;
import com.example.erp.domain.inventory.model.StockFlowRecord;
import com.example.erp.domain.inventory.model.StockTransferEntity;
import com.example.erp.domain.inventory.model.StockTransferItem;
import com.example.erp.domain.inventory.repository.StockBalanceRepository;
import com.example.erp.domain.inventory.repository.StockFlowRepository;
import com.example.erp.domain.inventory.repository.StockTransferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 确认调拨。
 *
 * 编排两个聚合：加载调拨单 → confirm()（状态校验）→
 * 按固定顺序更新源仓扣减 + 目标仓增加 → 写流水 → 保存。
 *
 * 固定顺序：先扣源仓，再加目标仓；同一仓库内商品按 productId 升序处理。
 * 整个过程在同一个事务内。
 */
@Component
@RequiredArgsConstructor
public class ConfirmStockTransferHandler {

    private final StockTransferRepository transferRepository;
    private final StockBalanceRepository balanceRepository;
    private final StockFlowRepository flowRepository;
    private final FlowNoGenerator flowNoGenerator;

    @Transactional(rollbackFor = Exception.class)
    public void handle(ConfirmStockTransferCommand command) {
        StockTransferEntity transfer = transferRepository.findById(command.id())
                .orElseThrow(() -> new StockTransferNotFoundException(command.id()));

        transfer.confirm(command.operatorId());

        // 按 productId 合并数量
        Map<Long, BigDecimal> quantityByProduct = transfer.getItems().stream()
                .collect(Collectors.groupingBy(
                        StockTransferItem::getProductId,
                        Collectors.reducing(BigDecimal.ZERO, StockTransferItem::getQuantity, BigDecimal::add)));

        Long sourceId = transfer.getSourceWarehouseId();
        Long targetId = transfer.getTargetWarehouseId();

        // 构造待更新的余额键：(warehouseId, productId)，先源仓后目标仓，同一仓库内按 productId 升序
        List<long[]> keyOrder = new ArrayList<>();
        quantityByProduct.keySet().stream()
                .sorted()
                .forEach(p -> keyOrder.add(new long[]{sourceId, p}));
        quantityByProduct.keySet().stream()
                .sorted()
                .forEach(p -> keyOrder.add(new long[]{targetId, p}));
        // 再按 warehouseId、productId 升序，保证整体顺序一致
        keyOrder.sort(Comparator.comparingLong((long[] k) -> k[0])
                .thenComparingLong(k -> k[1]));

        for (long[] key : keyOrder) {
            Long warehouseId = key[0];
            Long productId = key[1];
            BigDecimal delta = quantityByProduct.get(productId);

            StockBalanceEntity balance = balanceRepository.findByWarehouseAndProduct(warehouseId, productId)
                    .orElseGet(() -> StockBalanceEntity.createIfAbsent(warehouseId, productId));

            BigDecimal beforeQty = balance.getQuantity();
            BigDecimal beforeLocked = balance.getLocked();

            if (warehouseId.equals(sourceId)) {
                // 源仓：直接扣减（DECREASE）
                balance.decrease(delta);
                balanceRepository.save(balance);
                BigDecimal afterQty = balance.getQuantity();
                BigDecimal afterLocked = balance.getLocked();
                flowRepository.save(new StockFlowRecord(
                        flowNoGenerator.next(),
                        warehouseId, productId,
                        StockFlowChangeType.DECREASE,
                        "STOCK_TRANSFER", transfer.getId(), transfer.getTransferNo(),
                        beforeQty, beforeLocked,
                        delta.negate(), BigDecimal.ZERO,
                        afterQty, afterLocked,
                        command.operatorId(),
                        "调拨源仓扣减"
                ));
            } else {
                // 目标仓：累加（INCREASE，不存在时已初始化）
                balance.increase(delta);
                balanceRepository.save(balance);
                BigDecimal afterQty = balance.getQuantity();
                BigDecimal afterLocked = balance.getLocked();
                flowRepository.save(new StockFlowRecord(
                        flowNoGenerator.next(),
                        warehouseId, productId,
                        StockFlowChangeType.INCREASE,
                        "STOCK_TRANSFER", transfer.getId(), transfer.getTransferNo(),
                        beforeQty, beforeLocked,
                        delta, BigDecimal.ZERO,
                        afterQty, afterLocked,
                        command.operatorId(),
                        "调拨目标仓增加"
                ));
            }
        }

        transferRepository.save(transfer);
    }
}
