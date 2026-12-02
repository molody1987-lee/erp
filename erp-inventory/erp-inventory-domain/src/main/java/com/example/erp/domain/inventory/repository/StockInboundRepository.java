package com.example.erp.domain.inventory.repository;

import com.example.erp.domain.inventory.model.StockInboundEntity;

import java.util.Optional;

/**
 * 入库单仓储接口，定义在 Domain，面向聚合。
 */
public interface StockInboundRepository {

    Optional<StockInboundEntity> findById(Long id);

    /**
     * 保存入库单（按是否存在 id 决定插入或更新），返回持久化后的主键。
     */
    Long save(StockInboundEntity stockInboundEntity);
}
