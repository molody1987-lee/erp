package com.example.erp.application.order.port;

import java.math.BigDecimal;
import java.util.List;

/**
 * 库存服务端口（出站端口）。
 *
 * 应用层只依赖该接口，具体实现（OpenFeign）位于 infrastructure 模块。
 */
public interface InventoryPort {

    /**
     * 创建库存锁定，返回库存服务生成的锁定单号。
     */
    String reserve(ReservationRequest request);

    /**
     * 释放库存锁定。释放失败由实现方记录日志，不向上抛出。
     */
    void release(String reservationNo, ReleaseRequest request);

    record ReservationRequest(
            String sourceType,
            Long sourceId,
            String sourceNo,
            Long warehouseId,
            Long operatorId,
            List<ReservationItem> items
    ) {
    }

    record ReservationItem(
            Long productId,
            String productName,
            BigDecimal quantity
    ) {
    }

    record ReleaseRequest(
            Long operatorId,
            String reason
    ) {
    }
}
