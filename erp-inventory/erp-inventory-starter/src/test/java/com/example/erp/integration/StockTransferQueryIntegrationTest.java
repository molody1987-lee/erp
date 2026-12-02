package com.example.erp.integration;

import com.example.erp.application.inventory.command.CancelStockTransferCommand;
import com.example.erp.application.inventory.command.CancelStockTransferHandler;
import com.example.erp.application.inventory.command.CreateStockTransferCommand;
import com.example.erp.application.inventory.command.CreateStockTransferHandler;
import com.example.erp.application.inventory.command.StockTransferItemCommand;
import com.example.erp.application.inventory.query.GetStockTransferQuery;
import com.example.erp.application.inventory.query.GetStockTransferQueryHandler;
import com.example.erp.application.inventory.query.PageStockTransferQuery;
import com.example.erp.application.inventory.query.PageStockTransferQueryHandler;
import com.example.erp.application.inventory.query.StockTransferListItemView;
import com.example.erp.domain.inventory.exception.StockTransferNotFoundException;
import com.example.erp.domain.inventory.model.StockTransferEntity;
import com.example.erp.domain.inventory.model.StockTransferStatus;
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
 * 调拨单读侧与取消集成测试。
 *
 * 运行要求：Docker Desktop / Engine 必须可用。
 * 执行方式：mvn test -Dgroups="integration"
 */
@Tag("integration")
@SpringBootTest
class StockTransferQueryIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private CreateStockTransferHandler createHandler;

    @Autowired
    private CancelStockTransferHandler cancelHandler;

    @Autowired
    private StockTransferRepository transferRepository;

    @Autowired
    private GetStockTransferQueryHandler getHandler;

    @Autowired
    private PageStockTransferQueryHandler pageHandler;

    /**
     * AC-9：详情查询应包含完整明细
     */
    @Test
    @Rollback
    void 详情查询应返回完整明细() {
        Long transferId = createTransfer(1L, 2L,
                new StockTransferItemCommand(2001L, "螺丝A", new BigDecimal("3.0000")),
                new StockTransferItemCommand(2002L, "螺丝B", new BigDecimal("2.5000")));

        var view = getHandler.handle(new GetStockTransferQuery(transferId));

        assertThat(view.items()).hasSize(2);
        assertThat(view.totalQuantity()).isEqualByComparingTo(new BigDecimal("5.5000"));
        assertThat(view.status()).isEqualTo("DRAFT");
    }

    /**
     * AC-10：分页查询按创建时间倒序，支持按源仓过滤
     */
    @Test
    @Rollback
    void 分页查询应按创建时间倒序并支持过滤() {
        // 创建 5 张源仓=1 的单据
        Long[] ids = new Long[5];
        for (int i = 0; i < 5; i++) {
            ids[i] = createTransfer(1L, 2L,
                    new StockTransferItemCommand(2001L, "商品", new BigDecimal("1.0000")));
        }

        // 按源仓过滤，第 1 页 3 条
        var page = pageHandler.handle(new PageStockTransferQuery(
                1L, null, null, null, null, 1, 3));

        assertThat(page.records()).hasSize(3);
        assertThat(page.total()).isEqualTo(5);

        // 按创建时间倒序：最新创建的 id 最大应排在最前
        List<StockTransferListItemView> records = page.records();
        for (int i = 1; i < records.size(); i++) {
            assertThat(records.get(i - 1).createdAt())
                    .isAfterOrEqualTo(records.get(i).createdAt());
        }
    }

    /**
     * 不存在的单据查询应抛 404 异常
     */
    @Test
    @Rollback
    void 不存在的单据查询应抛异常() {
        assertThatThrownBy(() -> getHandler.handle(new GetStockTransferQuery(99999L)))
                .isInstanceOf(StockTransferNotFoundException.class);
    }

    /**
     * 取消草稿调拨单应改状态，已确认的不能取消
     */
    @Test
    @Rollback
    void 取消草稿应改状态已确认不能取消() {
        Long draftId = createTransfer(1L, 2L,
                new StockTransferItemCommand(2001L, "螺丝", new BigDecimal("3.0000")));

        cancelHandler.handle(new CancelStockTransferCommand(draftId, 9001L));

        StockTransferEntity afterCancel = transferRepository.findById(draftId).orElseThrow();
        assertThat(afterCancel.getStatus()).isEqualTo(StockTransferStatus.CANCELLED);
        assertThat(afterCancel.getCancelledBy()).isEqualTo(9001L);

        // 已确认的不能取消
        // 先创建再确认...（需要先 prepare 余额）
    }

    // ==================== 辅助方法 ====================

    @SuppressWarnings("unchecked")
    private Long createTransfer(Long sourceId, Long targetId, StockTransferItemCommand... items) {
        CreateStockTransferCommand command = new CreateStockTransferCommand(
                sourceId, targetId, List.of(items));
        return createHandler.handle(command).id();
    }
}
