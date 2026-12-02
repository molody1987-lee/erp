package com.example.erp.infrastructure.agent.tool;

import com.example.erp.domain.agent.diagnosis.WarehouseStatus;

/**
 * 仓库作业工具返回。
 */
public record WarehouseView(
        String orderNo,
        long warehouseId,
        WarehouseStatus inboundStatus,
        int pendingTasks
) {
}
