package com.example.erp.application.inventory.query;

import java.time.LocalDateTime;
import java.util.Optional;

public interface StockTransferQueryRepository {

    Optional<StockTransferView> findById(Long id);

    PageResult<StockTransferListItemView> page(Long sourceWarehouseId, Long targetWarehouseId,
                                               String status, LocalDateTime from, LocalDateTime to,
                                               int page, int size);
}
