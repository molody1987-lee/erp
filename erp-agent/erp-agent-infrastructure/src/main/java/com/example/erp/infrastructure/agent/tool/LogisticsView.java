package com.example.erp.infrastructure.agent.tool;

import com.example.erp.domain.agent.diagnosis.LogisticsStatus;

/**
 * 物流工具返回。
 */
public record LogisticsView(
        String orderNo,
        String trackingNo,
        LogisticsStatus status,
        String lastNode,
        String updatedAt
) {
}
