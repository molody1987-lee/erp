package com.example.erp.infrastructure.agent.tool;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 到货诊断工具层（LangChain4j {@link Tool}）。
 *
 * 四个工具按诊断顺序定义：订单 → 物流 → 仓库 → 供应商；
 * 数据来源由 {@link DeliveryDataSource} 提供，生产实现为 OpenFeign 调用。
 */
@Component
@RequiredArgsConstructor
public class DeliveryQueryTools {

    private final DeliveryDataSource dataSource;

    @Tool("查询订单状态与预计到货时间")
    public OrderStatusView queryOrderStatus(@P("订单号，例如 PO-002") String orderNo) {
        return dataSource.order(orderNo);
    }

    @Tool("查询物流节点与最新轨迹")
    public LogisticsView queryLogistics(@P("订单号，例如 PO-002") String orderNo) {
        return dataSource.logistics(orderNo);
    }

    @Tool("查询仓库作业状态，判断货物是否已入库")
    public WarehouseView queryWarehouseOperation(@P("订单号，例如 PO-002") String orderNo) {
        return dataSource.warehouse(orderNo);
    }

    @Tool("查询供应商履约状态；供应商服务不可用时会抛异常")
    public SupplierView querySupplier(@P("订单号，例如 PO-002") String orderNo) {
        return dataSource.supplier(orderNo);
    }
}
