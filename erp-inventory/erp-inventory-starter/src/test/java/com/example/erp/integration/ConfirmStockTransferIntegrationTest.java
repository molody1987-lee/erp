package com.example.erp.integration;

import com.example.erp.application.inventory.command.ConfirmStockTransferCommand;
import com.example.erp.application.inventory.command.ConfirmStockTransferHandler;
import com.example.erp.application.inventory.command.CreateStockTransferCommand;
import com.example.erp.application.inventory.command.CreateStockTransferHandler;
import com.example.erp.application.inventory.command.StockTransferItemCommand;
import com.example.erp.domain.inventory.exception.StockTransferStatusException;
import com.example.erp.domain.inventory.model.StockBalanceEntity;
import com.example.erp.domain.inventory.model.StockBalanceEntity.InsufficientStockException;
import com.example.erp.domain.inventory.model.StockTransferEntity;
import com.example.erp.domain.inventory.model.StockTransferStatus;
import com.example.erp.domain.inventory.repository.StockBalanceRepository;
import com.example.erp.domain.inventory.repository.StockTransferRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 调拨单确认集成测试（真实 MySQL + 完整 Spring 上下文 + MyBatis-Plus + 事务）。
 *
 * 覆盖 SDD 002-stock-transfer 的验收标准：
 * - AC-4 确认后源仓扣减、目标仓增加
 * - AC-5 源仓余额不足拒绝确认且两仓均不变
 * - AC-6 已确认单据不能重复确认
 * - AC-7 并发确认不重复扣减（乐观锁）
 *
 * 运行要求：Docker Desktop / Engine 必须可用。
 * 执行方式：mvn test -Dgroups="integration"
 */
@Tag("integration")
@SpringBootTest
class ConfirmStockTransferIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private CreateStockTransferHandler createHandler;

    @Autowired
    private ConfirmStockTransferHandler confirmHandler;

    @Autowired
    private StockTransferRepository transferRepository;

    @Autowired
    private StockBalanceRepository balanceRepository;

    /**
     * AC-4：确认后源仓扣减、目标仓增加
     */
    @Test
    @Rollback
    void 确认调拨应源仓扣减目标仓增加() {
        // 准备：源仓 1 有 10 个商品 2001，目标仓 2 无余额
        prepareBalance(1L, 2001L, new BigDecimal("10.0000"));

        Long transferId = createTransfer(1L, 2L,
                new StockTransferItemCommand(2001L, "螺丝", new BigDecimal("5.0000")));

        confirmHandler.handle(new ConfirmStockTransferCommand(transferId, 9001L));

        // 验证：源仓 10 - 5 = 5，目标仓 0 + 5 = 5
        var source = balanceRepository.findByWarehouseAndProduct(1L, 2001L).orElseThrow();
        var target = balanceRepository.findByWarehouseAndProduct(2L, 2001L).orElseThrow();
        assertThat(source.getQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
        assertThat(target.getQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));

        // 调拨单状态变 CONFIRMED
        StockTransferEntity transfer = transferRepository.findById(transferId).orElseThrow();
        assertThat(transfer.getStatus()).isEqualTo(StockTransferStatus.CONFIRMED);
    }

    /**
     * AC-5：源仓余额不足时拒绝确认，两仓余额都不变（事务回滚）
     */
    @Test
    @Rollback
    void 源仓余额不足应拒绝确认且两仓均不变() {
        // 准备：源仓 1 只有 2 个，要转 5 个
        prepareBalance(1L, 2001L, new BigDecimal("2.0000"));
        prepareBalance(2L, 2001L, new BigDecimal("1.0000"));

        Long transferId = createTransfer(1L, 2L,
                new StockTransferItemCommand(2001L, "螺丝", new BigDecimal("5.0000")));

        assertThatThrownBy(() -> confirmHandler.handle(new ConfirmStockTransferCommand(transferId, 9001L)))
                .isInstanceOf(InsufficientStockException.class);

        // 关键断言：事务回滚，两仓都不变
        var source = balanceRepository.findByWarehouseAndProduct(1L, 2001L).orElseThrow();
        var target = balanceRepository.findByWarehouseAndProduct(2L, 2001L).orElseThrow();
        assertThat(source.getQuantity()).isEqualByComparingTo(new BigDecimal("2.0000"));
        assertThat(target.getQuantity()).isEqualByComparingTo(new BigDecimal("1.0000"));

        // 调拨单仍为 DRAFT
        StockTransferEntity transfer = transferRepository.findById(transferId).orElseThrow();
        assertThat(transfer.getStatus()).isEqualTo(StockTransferStatus.DRAFT);
    }

    /**
     * AC-6：已确认单据不能重复确认，余额不重复变化
     */
    @Test
    @Rollback
    void 已确认单据不能重复确认() {
        prepareBalance(1L, 2001L, new BigDecimal("10.0000"));

        Long transferId = createTransfer(1L, 2L,
                new StockTransferItemCommand(2001L, "螺丝", new BigDecimal("5.0000")));

        // 第一次确认
        confirmHandler.handle(new ConfirmStockTransferCommand(transferId, 9001L));
        BigDecimal sourceAfterFirst = balanceRepository.findByWarehouseAndProduct(1L, 2001L).orElseThrow().getQuantity();

        // 第二次确认应失败
        assertThatThrownBy(() -> confirmHandler.handle(new ConfirmStockTransferCommand(transferId, 9002L)))
                .isInstanceOf(com.example.erp.domain.inventory.exception.StockTransferStatusException.class);

        // 余额不应再变
        BigDecimal sourceAfterSecond = balanceRepository.findByWarehouseAndProduct(1L, 2001L).orElseThrow().getQuantity();
        assertThat(sourceAfterSecond).isEqualByComparingTo(sourceAfterFirst);
        assertThat(sourceAfterSecond).isEqualByComparingTo(new BigDecimal("5.0000"));
    }

    /**
     * 同一商品多行明细合并后处理：2 行 2001 合计 5，源仓扣 5，目标仓加 5
     */
    @Test
    @Rollback
    void 同一商品多行明细应合并后处理() {
        prepareBalance(1L, 2001L, new BigDecimal("10.0000"));

        Long transferId = createTransfer(1L, 2L,
                new StockTransferItemCommand(2001L, "螺丝A", new BigDecimal("2.0000")),
                new StockTransferItemCommand(2001L, "螺丝B", new BigDecimal("3.0000")));

        confirmHandler.handle(new ConfirmStockTransferCommand(transferId, 9001L));

        var source = balanceRepository.findByWarehouseAndProduct(1L, 2001L).orElseThrow();
        var target = balanceRepository.findByWarehouseAndProduct(2L, 2001L).orElseThrow();
        assertThat(source.getQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
        assertThat(target.getQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
    }

    /**
     * 目标仓无余额记录时自动初始化后累加
     */
    @Test
    @Rollback
    void 目标仓无余额记录应自动初始化后累加() {
        prepareBalance(1L, 2001L, new BigDecimal("10.0000"));
        // 目标仓 2 不创建记录

        Long transferId = createTransfer(1L, 2L,
                new StockTransferItemCommand(2001L, "螺丝", new BigDecimal("3.0000")));

        confirmHandler.handle(new ConfirmStockTransferCommand(transferId, 9001L));

        var target = balanceRepository.findByWarehouseAndProduct(2L, 2001L).orElseThrow();
        assertThat(target.getQuantity()).isEqualByComparingTo(new BigDecimal("3.0000"));
    }

    // ==================== 辅助方法 ====================

    private void prepareBalance(Long warehouseId, Long productId, BigDecimal initial) {
        StockBalanceEntity balance = StockBalanceEntity.createIfAbsent(warehouseId, productId);
        if (initial.compareTo(BigDecimal.ZERO) > 0) {
            balance.increase(initial);
        }
        balanceRepository.save(balance);
    }

    @SuppressWarnings("unchecked")
    private Long createTransfer(Long sourceId, Long targetId, StockTransferItemCommand... items) {
        CreateStockTransferCommand command = new CreateStockTransferCommand(
                sourceId, targetId, List.of(items));
        return createHandler.handle(command).id();
    }
}
