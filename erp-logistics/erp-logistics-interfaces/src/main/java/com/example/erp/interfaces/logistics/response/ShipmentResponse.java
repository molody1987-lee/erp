package com.example.erp.interfaces.logistics.response;

import com.example.erp.application.logistics.query.ShipmentView;

/**
 * 物流轨迹响应。
 */
public record ShipmentResponse(
        String orderNo,
        String trackingNo,
        String status,
        String lastNode,
        String updatedAt
) {
    public static ShipmentResponse from(ShipmentView view) {
        return new ShipmentResponse(
                view.orderNo(),
                view.trackingNo(),
                view.status().name(),
                view.lastNode(),
                view.updatedAt() == null ? null : view.updatedAt().toString());
    }
}
