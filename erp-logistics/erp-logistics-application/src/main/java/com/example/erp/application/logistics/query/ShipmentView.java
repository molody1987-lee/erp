package com.example.erp.application.logistics.query;

import com.example.erp.domain.logistics.model.ShipmentStatus;

import java.time.LocalDateTime;

/**
 * 物流轨迹读模型。
 */
public record ShipmentView(
        String orderNo,
        String trackingNo,
        ShipmentStatus status,
        String lastNode,
        LocalDateTime updatedAt
) {
}
