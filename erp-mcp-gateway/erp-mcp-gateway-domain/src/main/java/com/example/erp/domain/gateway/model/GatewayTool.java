package com.example.erp.domain.gateway.model;

/**
 * 网关对外暴露的 MCP 工具。
 */
public enum GatewayTool {

    ORDER_STATUS("queryOrderStatus", "查询采购订单状态与供应商"),
    LOGISTICS("queryLogistics", "查询订单的物流节点与最新轨迹"),
    WAREHOUSE_OPERATION("queryWarehouseOperation", "查询订单在仓库的作业/入库状态"),
    SUPPLIER("querySupplier", "查询订单对应供应商的履约状态");

    private final String toolName;
    private final String description;

    GatewayTool(String toolName, String description) {
        this.toolName = toolName;
        this.description = description;
    }

    public String toolName() {
        return toolName;
    }

    public String description() {
        return description;
    }
}
