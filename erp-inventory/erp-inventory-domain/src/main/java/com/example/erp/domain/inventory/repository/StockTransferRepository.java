package com.example.erp.domain.inventory.repository;

import com.example.erp.domain.inventory.model.StockTransferEntity;

import java.util.Optional;

/**
 * 调拨单仓储接口。
 */
public interface StockTransferRepository {

    Optional<StockTransferEntity> findById(Long id);

    Long save(StockTransferEntity entity);
}
