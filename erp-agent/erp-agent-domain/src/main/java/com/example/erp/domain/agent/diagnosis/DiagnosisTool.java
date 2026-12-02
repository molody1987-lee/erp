package com.example.erp.domain.agent.diagnosis;

import java.util.Arrays;
import java.util.Optional;

/**
 * 到货诊断可用的证据工具。
 */
public enum DiagnosisTool {

    ORDER_STATUS("queryOrderStatus"),
    LOGISTICS("queryLogistics"),
    WAREHOUSE_OPERATION("queryWarehouseOperation"),
    SUPPLIER("querySupplier");

    private final String toolName;

    DiagnosisTool(String toolName) {
        this.toolName = toolName;
    }

    public String toolName() {
        return toolName;
    }

    public static Optional<DiagnosisTool> fromToolName(String toolName) {
        return Arrays.stream(values())
                .filter(tool -> tool.toolName.equals(toolName))
                .findFirst();
    }
}
