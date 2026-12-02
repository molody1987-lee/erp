package com.example.erp.domain.inventory.repository;

import com.example.erp.domain.inventory.model.StockReservationEntity;

import java.util.Optional;

/**
 * 单据锁定记录仓储接口（Domain 层定义）。
 */
public interface StockReservationRepository {

    /**
     * 按 reservationNo 查找锁定记录（含明细）。
     */
    Optional<StockReservationEntity> findByReservationNo(String reservationNo);

    /**
     * 按 sourceType + sourceId 查找锁定记录（含明细）。
     * 一个来源单据通常对应一条锁定记录。
     */
    Optional<StockReservationEntity> findBySource(String sourceType, Long sourceId);

    /**
     * 保存锁定记录（含明细）。返回持久化后的主键。
     */
    Long save(StockReservationEntity reservation);
}
