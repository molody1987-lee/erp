package com.example.erp.application.gateway.query;

/**
 * 物流轨迹视图。
 */
public record LogisticsView(
        String orderNo,
        String trackingNo,
        String status,
        String lastNode,
        String updatedAt
) {
}
