package com.example.erp.infrastructure.agent.tool;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 到货诊断工具层（LangChain4j {@link Tool}）。
 *
 * 四个工具按诊断顺序定义：订单 → 物流 → 仓库 → 供应商；
 * 数据来源由 {@link DeliveryDataSource} 提供，生产实现为 OpenFeign 调用。
 *
 * <p>支持故障注入：配置 {@code erp.agent.fault-injection} 后，指定订单的指定工具会直接抛异常，
 * 用于验证「工具失败 → 证据缺口」这条兜底链路。默认空值表示关闭，生产环境不生效。
 * 格式：{@code PO-105:LOGISTICS+SUPPLIER;PO-901:ALL}。
 */
@Component
@RequiredArgsConstructor
public class DeliveryQueryTools {

    private static final String ALL_TOOLS = "ALL";

    private final DeliveryDataSource dataSource;

    @Value("${erp.agent.fault-injection:}")
    private String faultRules;

    @Tool("查询订单状态与预计到货时间")
    public OrderStatusView queryOrderStatus(@P("订单号，例如 PO-002") String orderNo) {
        failIfInjected("ORDER_STATUS", orderNo);
        return dataSource.order(orderNo);
    }

    @Tool("查询物流节点与最新轨迹")
    public LogisticsView queryLogistics(@P("订单号，例如 PO-002") String orderNo) {
        failIfInjected("LOGISTICS", orderNo);
        return dataSource.logistics(orderNo);
    }

    @Tool("查询仓库作业状态，判断货物是否已入库")
    public WarehouseView queryWarehouseOperation(@P("订单号，例如 PO-002") String orderNo) {
        failIfInjected("WAREHOUSE_OPERATION", orderNo);
        return dataSource.warehouse(orderNo);
    }

    @Tool("查询供应商履约状态；供应商服务不可用时会抛异常")
    public SupplierView querySupplier(@P("订单号，例如 PO-002") String orderNo) {
        failIfInjected("SUPPLIER", orderNo);
        return dataSource.supplier(orderNo);
    }

    private void failIfInjected(String tool, String orderNo) {
        if (faultRules == null || faultRules.isBlank() || orderNo == null) {
            return;
        }
        Set<String> injected = parseRules().getOrDefault(orderNo.trim().toUpperCase(Locale.ROOT), Set.of());
        if (injected.contains(ALL_TOOLS) || injected.contains(tool)) {
            throw new IllegalStateException("故障注入：模拟 " + tool + " 下游不可用");
        }
    }

    /**
     * 每次调用现解析，避免为测试钩子引入额外的生命周期与线程安全成本。
     */
    private Map<String, Set<String>> parseRules() {
        Map<String, Set<String>> rules = new HashMap<>();
        for (String rule : faultRules.split(";")) {
            if (rule.isBlank()) {
                continue;
            }
            int separator = rule.indexOf(':');
            if (separator <= 0 || separator == rule.length() - 1) {
                throw new IllegalStateException("故障注入配置格式错误：" + rule + "，应为 ORDER:TOOL+TOOL");
            }
            String orderNo = rule.substring(0, separator).trim().toUpperCase(Locale.ROOT);
            Set<String> tools = new HashSet<>(Arrays.asList(
                    rule.substring(separator + 1).trim().toUpperCase(Locale.ROOT).split("\\+")));
            rules.put(orderNo, tools);
        }
        return rules;
    }
}
