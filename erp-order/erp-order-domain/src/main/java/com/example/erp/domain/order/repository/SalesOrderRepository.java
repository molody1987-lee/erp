package com.example.erp.domain.order.repository;

import com.example.erp.domain.order.model.SalesOrderEntity;

import java.util.Optional;

/**
 * 销售订单仓储接口（Domain 层），实现位于 Infrastructure。
 */
public interface SalesOrderRepository {

    Optional<SalesOrderEntity> findById(Long id);

    Long save(SalesOrderEntity order);

    void delete(Long id);
}
