package com.example.erp.application.inventory.command;

import com.example.erp.application.inventory.FlowNoGenerator;
import com.example.erp.domain.inventory.exception.StockReservationStatusException;
import com.example.erp.domain.inventory.model.StockBalanceEntity;
import com.example.erp.domain.inventory.model.StockFlowChangeType;
import com.example.erp.domain.inventory.model.StockFlowRecord;
import com.example.erp.domain.inventory.model.StockReservationEntity;
import com.example.erp.domain.inventory.model.StockReservationItem;
import com.example.erp.domain.inventory.model.StockReservationStatus;
import com.example.erp.domain.inventory.repository.StockBalanceRepository;
import com.example.erp.domain.inventory.repository.StockFlowRepository;
import com.example.erp.domain.inventory.repository.StockReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 释放锁定（销售订单取消 → 调用库存释放锁定）。
 *
 * 编排逻辑：
 * 1. 按 reservationNo 查锁定记录 → 校验状态是 OCCUPIED
 * 2. reservation.release(operatorId, reason)
 * 3. 按 reservation 明细循环：查余额 → release(delta) → 保存 → 写流水
 * 4. 保存 reservation（状态变 CANCELLED）
 *
 * 所有操作在同一事务内。
 */
@Component
@RequiredArgsConstructor
public class ReleaseReservationHandler {

    private final StockReservationRepository reservationRepository;
    private final StockBalanceRepository balanceRepository;
    private final StockFlowRepository flowRepository;
    private final FlowNoGenerator flowNoGenerator;

    @Transactional(rollbackFor = Exception.class)
    public void handle(ReleaseReservationCommand command) {
        StockReservationEntity reservation = reservationRepository
                .findByReservationNo(command.reservationNo())
                .orElseThrow(() -> new StockReservationStatusException(
                        "锁定记录不存在：" + command.reservationNo()));

        // 状态守卫：只有 OCCUPIED 才能 release
        if (reservation.getStatus() != StockReservationStatus.OCCUPIED) {
            // 幂等：已经是 CANCELLED/CONFIRMED 的直接返回成功
            return;
        }

        // 状态变更
        reservation.release(command.operatorId(), command.reason());

        Long warehouseId = reservation.getWarehouseId();

        // 按明细合并 productId → quantity
        Map<Long, BigDecimal> qtyByProduct = reservation.getItems().stream()
                .collect(Collectors.groupingBy(
                        StockReservationItem::getProductId,
                        Collectors.reducing(BigDecimal.ZERO, StockReservationItem::getQuantity, BigDecimal::add)));

        for (Map.Entry<Long, BigDecimal> entry : qtyByProduct.entrySet()) {
            Long productId = entry.getKey();
            BigDecimal delta = entry.getValue();

            StockBalanceEntity balance = balanceRepository
                    .findByWarehouseAndProduct(warehouseId, productId)
                    .orElseThrow(() -> new StockReservationStatusException(
                            "余额不存在：仓库 " + warehouseId + "，商品 " + productId));

            BigDecimal beforeQty = balance.getQuantity();
            BigDecimal beforeLocked = balance.getLocked();

            balance.release(delta);
            balanceRepository.save(balance);

            BigDecimal afterQty = balance.getQuantity();
            BigDecimal afterLocked = balance.getLocked();

            flowRepository.save(new StockFlowRecord(
                    flowNoGenerator.next(),
                    warehouseId, productId,
                    StockFlowChangeType.RELEASE,
                    reservation.getSourceType(), reservation.getSourceId(), reservation.getSourceNo(),
                    beforeQty, beforeLocked,
                    BigDecimal.ZERO, delta.negate(),  // release: quantity 不变，locked -= delta
                    afterQty, afterLocked,
                    command.operatorId(),
                    "释放锁定：" + command.reason()
            ));
        }

        reservationRepository.save(reservation);
    }
}
