package com.example.erp.domain.inventory.repository;

import com.example.erp.domain.inventory.model.StockFlowRecord;

/**
 * 库存流水仓储接口（Domain 层定义）。
 *
 * 流水是 append-only，只有 insert，没有 update/delete。
 * 按 AGENTS.md 约束：PO 只能在 infrastructure 层，
 * 所以 Repository 的 save 方法接收 StockFlowRecord 值对象。
 */
public interface StockFlowRepository {

    /**
     * 写入一条流水（INSERT）。流水写入和库存变更在同一事务内。
     */
    Long save(StockFlowRecord record);
}
