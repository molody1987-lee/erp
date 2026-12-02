package com.example.erp.application.inventory.query;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 入库单读侧仓储接口，定义在 application 层，面向查询场景。
 * 返回 View 而非聚合。
 */
public interface StockInboundQueryRepository {

    /**
     * 详情查询：主表 + 明细。
     */
    Optional<StockInboundView> findById(Long id);

    /**
     * 按来源采购单号查询仓库作业状态（面向到货诊断）。
     */
    Optional<WarehouseOperationView> findOperationBySourceOrderNo(String sourceOrderNo);

    /**
     * 分页列表查询。
     *
     * @param warehouseId 仓库（可空）
     * @param status      状态（可空）
     * @param from        开始时间（可空）
     * @param to          结束时间（可空）
     * @param page        页码（从 1 开始）
     * @param size        每页大小
     */
    PageResult<StockInboundListItemView> page(Long warehouseId, String status,
                                              LocalDateTime from, LocalDateTime to,
                                              int page, int size);
}
