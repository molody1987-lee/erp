package com.example.erp.infrastructure.gateway.client;

public record ShipmentDTO(
        String orderNo,
        String trackingNo,
        String status,
        String lastNode,
        String updatedAt
) {
}
