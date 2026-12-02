package com.example.erp.application.order.query;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 销售订单查询仓储接口，定义在 Application（读侧），实现位于 Infrastructure。
 */
public interface SalesOrderQueryRepository {

    Optional<SalesOrderView> findById(Long id);

    PageResult<SalesOrderListItemView> page(String status, String customerName,
                                            LocalDateTime from, LocalDateTime to,
                                            int page, int size);
}
