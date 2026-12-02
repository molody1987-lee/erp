package com.example.erp.application.inventory.command;

import com.example.erp.application.inventory.FlowNoGenerator;
import com.example.erp.application.inventory.ReservationNoGenerator;
import com.example.erp.application.inventory.result.CreateReservationResult;
import com.example.erp.domain.inventory.model.StockBalanceEntity;
import com.example.erp.domain.inventory.model.StockFlowChangeType;
import com.example.erp.domain.inventory.model.StockFlowRecord;
import com.example.erp.domain.inventory.model.StockReservationEntity;
import com.example.erp.domain.inventory.model.StockReservationItem;
import com.example.erp.domain.inventory.repository.StockBalanceRepository;
import com.example.erp.domain.inventory.repository.StockFlowRepository;
import com.example.erp.domain.inventory.repository.StockReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 创建锁定记录（销售订单确认 → 调用库存锁库存）。
 *
 * 编排逻辑：
 * 1. 按 productId 合并明细数量（同一商品多行合并）
 * 2. 遍历每个商品：查询/初始化余额 → reserve(delta) → 保存余额 → 写流水
 * 3. 构造锁定记录聚合 → 保存（含明细）
 *
 * 所有操作在同一事务内，任何一步失败整体回滚。
 * 余额聚合的业务规则（可用库存不足抛异常）由聚合自身保证。
 */
@Component
@RequiredArgsConstructor
public class CreateReservationHandler {

    private final StockBalanceRepository balanceRepository;
    private final StockReservationRepository reservationRepository;
    private final StockFlowRepository flowRepository;
    private final ReservationNoGenerator reservationNoGenerator;
    private final FlowNoGenerator flowNoGenerator;

    private static final LocalDateTime DEFAULT_EXPIRE_OFFSET = LocalDateTime.now().plusMinutes(30);

    @Transactional(rollbackFor = Exception.class)
    public CreateReservationResult handle(ReserveInventoryCommand command) {
        // 合并同一商品的锁定数量
        Map<Long, BigDecimal> qtyByProduct = command.items().stream()
                .collect(Collectors.groupingBy(
                        ReserveInventoryCommand.ReserveItemCommand::productId,
                        Collectors.reducing(BigDecimal.ZERO,
                                ReserveInventoryCommand.ReserveItemCommand::quantity, BigDecimal::add)));

        // 锁定前先一次性查出所有余额，避免 N+1
        List<StockBalanceEntity> balances = balanceRepository.findAllByWarehouseAndProducts(
                command.warehouseId(), qtyByProduct.keySet());

        // 按 productId 建索引
        Map<Long, StockBalanceEntity> balanceMap = balances.stream()
                .collect(Collectors.toMap(StockBalanceEntity::getProductId, b -> b));

        BigDecimal totalLocked = BigDecimal.ZERO;

        for (ReserveInventoryCommand.ReserveItemCommand item : command.items()) {
            BigDecimal delta = item.quantity();

            StockBalanceEntity balance = balanceMap.get(item.productId());
            if (balance == null) {
                balance = StockBalanceEntity.createIfAbsent(command.warehouseId(), item.productId());
            }

            BigDecimal beforeQty = balance.getQuantity();
            BigDecimal beforeLocked = balance.getLocked();

            // 锁定（校验由聚合完成）
            balance.reserve(delta);
            balanceRepository.save(balance);

            BigDecimal afterQty = balance.getQuantity();
            BigDecimal afterLocked = balance.getLocked();

            // 写流水
            flowRepository.save(new StockFlowRecord(
                    flowNoGenerator.next(),
                    command.warehouseId(),
                    item.productId(),
                    StockFlowChangeType.RESERVE,
                    command.sourceType(),
                    command.sourceId(),
                    command.sourceNo(),
                    beforeQty, beforeLocked,
                    BigDecimal.ZERO, delta,  // reserve 不改变 quantity，只改变 locked
                    afterQty, afterLocked,
                    command.operatorId(),
                    "销售订单确认锁定"
            ));

            totalLocked = totalLocked.add(delta);
        }

        // 构造锁定记录
        String reservationNo = reservationNoGenerator.next();
        List<StockReservationItem> items = command.items().stream()
                .map(i -> new StockReservationItem(i.productId(), i.productName(), i.quantity()))
                .toList();

        StockReservationEntity reservation = StockReservationEntity.create(
                reservationNo,
                command.sourceType(), command.sourceId(), command.sourceNo(),
                command.warehouseId(),
                totalLocked,
                DEFAULT_EXPIRE_OFFSET,
                command.operatorId(),
                items
        );
        reservationRepository.save(reservation);

        return new CreateReservationResult(reservationNo, command.warehouseId(), (long) items.size());
    }
}
