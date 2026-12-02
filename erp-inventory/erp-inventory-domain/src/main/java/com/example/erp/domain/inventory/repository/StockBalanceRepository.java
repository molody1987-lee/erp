package com.example.erp.domain.inventory.repository;

import com.example.erp.domain.inventory.model.StockBalanceEntity;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 库存余额仓储接口，定义在 Domain，面向聚合。
 */
public interface StockBalanceRepository {

    /**
     * 按仓库 + 商品查找余额。
     */
    Optional<StockBalanceEntity> findByWarehouseAndProduct(Long warehouseId, Long productId);

    /**
     * 批量按仓库 + 多个商品查找余额。用于锁定/释放时一次性加载，避免 N+1。
     */
    List<StockBalanceEntity> findAllByWarehouseAndProducts(Long warehouseId, Collection<Long> productIds);

    /**
     * 保存余额（按是否存在 id 决定插入或更新），返回持久化后的主键。
     */
    Long save(StockBalanceEntity stockBalanceEntity);
}
