package com.example.erp.infrastructure.agent.client;

/**
 * 物流轨迹精简视图。
 */
public record ShipmentDTO(
        String orderNo,
        String trackingNo,
        String status,
        String lastNode,
        String updatedAt
) {
}
