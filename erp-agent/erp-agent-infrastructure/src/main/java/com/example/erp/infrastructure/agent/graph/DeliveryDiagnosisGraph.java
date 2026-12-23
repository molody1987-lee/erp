package com.example.erp.infrastructure.agent.graph;

import com.example.erp.application.agent.port.DeliveryDiagnosisPort.EvidenceItem;
import com.example.erp.application.agent.port.DeliveryDiagnosisPort.NodeMetric;
import com.example.erp.application.agent.port.DiagnosisPlanner;
import com.example.erp.application.agent.port.DiagnosisPlanner.DiagnosisPlan;
import com.example.erp.domain.agent.diagnosis.ControlSuggestion;
import com.example.erp.domain.agent.diagnosis.DeliveryFacts;
import com.example.erp.domain.agent.diagnosis.DiagnosisIntent;
import com.example.erp.domain.agent.diagnosis.DiagnosisRules;
import com.example.erp.domain.agent.diagnosis.DiagnosisTool;
import com.example.erp.domain.agent.diagnosis.RootCause;
import com.example.erp.infrastructure.agent.tool.DeliveryQueryTools;
import com.example.erp.infrastructure.agent.tool.LogisticsView;
import com.example.erp.infrastructure.agent.tool.OrderStatusView;
import com.example.erp.infrastructure.agent.tool.SupplierView;
import com.example.erp.infrastructure.agent.tool.WarehouseView;
import org.bsc.langgraph4j.CompiledGraph;
import org.bsc.langgraph4j.GraphInput;
import org.bsc.langgraph4j.RunnableConfig;
import org.bsc.langgraph4j.GraphDefinition;
import org.bsc.langgraph4j.GraphStateException;
import org.slf4j.MDC;
import org.bsc.langgraph4j.StateGraph;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.bsc.langgraph4j.action.AsyncEdgeAction.edge_async;
import static org.bsc.langgraph4j.action.AsyncNodeAction.node_async;

/**
 * 到货异常诊断状态图（LangGraph4j）。
 *
 * <pre>
 *   START → collect ─┬─(证据缺口)→ gate → output → END
 *                    └─(正常)→ judge → gate → output → END
 * </pre>
 *
 * 四个节点：信息收集、根因判断、证据门禁、输出与升级。
 * 三个兜底：工具失败走证据缺口（跳过 judge）、数据矛盾标记 BLOCK、处置动作只给建议不执行。
 */
@Component
public class DeliveryDiagnosisGraph {

    private static final String NODE_COLLECT = "collect";
    private static final String NODE_JUDGE = "judge";
    private static final String NODE_GATE = "gate";
    private static final String NODE_OUTPUT = "output";

    private final DeliveryQueryTools tools;
    private final DiagnosisPlanner planner;
    private final CompiledGraph<DiagnosisState> compiledGraph;

    public DeliveryDiagnosisGraph(DeliveryQueryTools tools, DiagnosisPlanner planner) {
        this.tools = tools;
        this.planner = planner;
        this.compiledGraph = buildGraph();
    }

    public DiagnosisState invoke(Map<String, Object> input) {
        return compiledGraph.invoke(GraphInput.args(input), RunnableConfig.empty())
                .orElseThrow(() -> new IllegalStateException("诊断流程图未返回结果"));
    }

    private CompiledGraph<DiagnosisState> buildGraph() {
        StateGraph<DiagnosisState> graph = new StateGraph<>(DiagnosisState::new);
        try {
            // 节点运行在图的线程池上，MDC 不跨线程，需从 state 恢复后再执行
            graph.addNode(NODE_COLLECT, node_async(state -> withTrace(state, () -> collect(state))));
            graph.addNode(NODE_JUDGE, node_async(state -> withTrace(state, () -> judge(state))));
            graph.addNode(NODE_GATE, node_async(state -> withTrace(state, () -> gate(state))));
            graph.addNode(NODE_OUTPUT, node_async(state -> withTrace(state, () -> output(state))));

            graph.addEdge(GraphDefinition.START, NODE_COLLECT);
            graph.addConditionalEdges(NODE_COLLECT,
                    edge_async(state -> state.evidenceGap() || state.outOfScope()
                            ? NODE_GATE : NODE_JUDGE),
                    Map.of(NODE_JUDGE, NODE_JUDGE, NODE_GATE, NODE_GATE));
            graph.addEdge(NODE_JUDGE, NODE_GATE);
            graph.addEdge(NODE_GATE, NODE_OUTPUT);
            graph.addEdge(NODE_OUTPUT, GraphDefinition.END);

            return graph.compile();
        } catch (GraphStateException e) {
            throw new IllegalStateException("构建到货诊断流程图失败", e);
        }
    }

    // ---------- 节点一：信息收集 ----------

    /**
     * 从状态恢复 MDC 后执行节点。
     * <p>
     * 节点由 LangGraph4j 调度到独立线程，Servlet 过滤器写入的 MDC 不会自动继承，
     * 不恢复会导致日志缺失 traceId、Feign 出站头为空。
     */
    private Map<String, Object> withTrace(DiagnosisState state, Supplier<Map<String, Object>> body) {
        String traceId = state.traceId();
        if (traceId != null && !traceId.isBlank()) {
            MDC.put("traceId", traceId);
        }
        try {
            return body.get();
        } finally {
            MDC.remove("traceId");
        }
    }

    private Map<String, Object> collect(DiagnosisState state) {
        long startedAt = System.nanoTime();
        List<EvidenceItem> evidence = new ArrayList<>(state.evidence());

        DiagnosisPlan plan;
        try {
            plan = planner.plan(state.question(), state.orderNo());
        } catch (RuntimeException e) {
            // 规划失败时退回全量工具，保证诊断不中断
            plan = new DiagnosisPlan(
                    DiagnosisIntent.DELIVERY_DIAGNOSIS,
                    EnumSet.allOf(DiagnosisTool.class),
                    state.orderNo());
            evidence.add(new EvidenceItem("planner", false,
                    e.getClass().getSimpleName() + ": " + e.getMessage()));
        }

        if (plan.intent() == DiagnosisIntent.OUT_OF_SCOPE) {
            evidence.add(new EvidenceItem("planner", true,
                    "OUT_OF_SCOPE tools=[] orderNo=" + state.orderNo()));
            List<NodeMetric> metrics = appendMetric(state.metrics(), NODE_COLLECT, startedAt,
                    evidence.stream().mapToLong(item -> estimateTokens(item.summary())).sum(), 0);
            return Map.of(
                    "facts", new DeliveryFacts(null, null, null, null),
                    "evidenceGap", false,
                    "outOfScope", true,
                    "evidence", evidence,
                    "metrics", metrics);
        }
        evidence.add(new EvidenceItem("planner", true,
                plan.intent() + " tools=" + plan.tools()));

        boolean evidenceGap = false;

        OrderStatusView order = null;
        if (plan.tools().contains(DiagnosisTool.ORDER_STATUS)) {
            try {
                order = tools.queryOrderStatus(state.orderNo());
                evidence.add(new EvidenceItem("queryOrderStatus", true, order.toString()));
            } catch (RuntimeException e) {
                evidenceGap = true;
                evidence.add(failed("queryOrderStatus", e));
            }
        }

        LogisticsView logistics = null;
        if (plan.tools().contains(DiagnosisTool.LOGISTICS)) {
            try {
                logistics = tools.queryLogistics(state.orderNo());
                evidence.add(new EvidenceItem("queryLogistics", true, logistics.toString()));
            } catch (RuntimeException e) {
                evidenceGap = true;
                evidence.add(failed("queryLogistics", e));
            }
        }

        WarehouseView warehouse = null;
        if (plan.tools().contains(DiagnosisTool.WAREHOUSE_OPERATION)) {
            try {
                warehouse = tools.queryWarehouseOperation(state.orderNo());
                evidence.add(new EvidenceItem("queryWarehouseOperation", true, warehouse.toString()));
            } catch (RuntimeException e) {
                evidenceGap = true;
                evidence.add(failed("queryWarehouseOperation", e));
            }
        }

        SupplierView supplier = null;
        if (plan.tools().contains(DiagnosisTool.SUPPLIER)) {
            try {
                supplier = tools.querySupplier(state.orderNo());
                evidence.add(new EvidenceItem("querySupplier", true, supplier.toString()));
            } catch (RuntimeException e) {
                evidenceGap = true;
                evidence.add(failed("querySupplier", e));
            }
        }

        DeliveryFacts facts = new DeliveryFacts(
                order == null ? null : order.status(),
                logistics == null ? null : logistics.status(),
                warehouse == null ? null : warehouse.inboundStatus(),
                supplier == null ? null : supplier.status());

        // 齐备性校验：字段缺失且因此判不出根因时，视为证据缺口，禁止进入推断环节。
        // 否则 planner 漏选工具会表现为「无法定位」，把「缺数据」伪装成「没问题」。
        if (DiagnosisRules.isEvidenceInsufficient(facts)) {
            evidenceGap = true;
        }

        List<NodeMetric> metrics = appendMetric(state.metrics(), NODE_COLLECT, startedAt,
                evidence.stream().mapToLong(item -> estimateTokens(item.summary())).sum(),
                plan.tools().size());

        return Map.of(
                "facts", facts,
                "evidenceGap", evidenceGap,
                "outOfScope", false,
                "evidence", evidence,
                "metrics", metrics);
    }

    // ---------- 节点二：根因判断 ----------

    private Map<String, Object> judge(DiagnosisState state) {
        long startedAt = System.nanoTime();
        DeliveryFacts facts = state.facts();
        boolean contradiction = DiagnosisRules.hasContradiction(facts);
        RootCause rootCause = contradiction
                ? RootCause.DATA_CONTRADICTION
                : DiagnosisRules.judge(facts);
        // 不变量：reliedOn 只能指向真实成功返回的证据，不得声明未调用的工具。
        // 当前齐备性校验会把「缺证据且判不出」的场景拦在 judge 之前，因此这里通常不会裁掉任何元素；
        // 保留它是为了把该契约显式化，避免后续放宽校验或新增判定路径时出现「引用不存在的数据」。
        List<String> called = state.evidence().stream()
                .filter(EvidenceItem::success)
                .map(EvidenceItem::tool)
                .toList();
        List<String> reliedOn = reliedOn(rootCause).stream()
                .filter(called::contains)
                .toList();

        List<NodeMetric> metrics = appendMetric(state.metrics(), NODE_JUDGE, startedAt,
                estimateTokens(rootCause.name() + reliedOn), 0);

        return Map.of(
                "rootCause", rootCause,
                "contradiction", contradiction,
                "reliedOn", reliedOn,
                "metrics", metrics);
    }

    // ---------- 节点三：证据门禁 ----------

    private Map<String, Object> gate(DiagnosisState state) {
        long startedAt = System.nanoTime();
        RootCause rootCause;
        ControlSuggestion control;
        String conclusion;
        String suggestedAction;

        if (state.outOfScope()) {
            rootCause = RootCause.UNDETERMINED;
            control = ControlSuggestion.HUMAN;
            conclusion = "问题与到货异常诊断无关，未调用任何诊断工具";
            suggestedAction = "建议提供订单号并描述到货异常后重试";
        } else {
            rootCause = state.evidenceGap() ? RootCause.EVIDENCE_GAP : state.rootCause();
            control = DiagnosisRules.control(state.evidenceGap(), state.contradiction(), rootCause);
            conclusion = conclusionFor(rootCause, state.evidence());
            suggestedAction = actionFor(rootCause);
        }

        List<NodeMetric> metrics = appendMetric(state.metrics(), NODE_GATE, startedAt,
                estimateTokens(conclusion + suggestedAction), 0);

        return Map.of(
                "rootCause", rootCause,
                "control", control,
                "conclusion", conclusion,
                "suggestedAction", suggestedAction,
                "metrics", metrics);
    }

    // ---------- 节点四：输出与升级 ----------

    private Map<String, Object> output(DiagnosisState state) {
        long startedAt = System.nanoTime();
        String answer = "结论：" + state.conclusion()
                + "；根因=" + state.rootCause()
                + "；控制建议=" + state.control()
                + "；建议动作=" + state.suggestedAction() + "（执行前需人工确认）";

        List<NodeMetric> metrics = appendMetric(state.metrics(), NODE_OUTPUT, startedAt,
                estimateTokens(answer), 0);

        return Map.of(
                "answer", answer,
                "metrics", metrics);
    }

    // ---------- 规则辅助 ----------

    private static List<String> reliedOn(RootCause rootCause) {
        return switch (rootCause) {
            case SUPPLIER_OUT_OF_STOCK -> List.of("querySupplier");
            case ORDER_NOT_SHIPPED -> List.of("queryOrderStatus", "queryLogistics");
            case LOGISTICS_DELAYED -> List.of("queryLogistics");
            case WAREHOUSE_PENDING_INBOUND -> List.of("queryLogistics", "queryWarehouseOperation");
            case WAREHOUSE_INBOUND_REJECTED -> List.of("queryWarehouseOperation");
            case NO_ANOMALY -> List.of("queryLogistics", "queryWarehouseOperation", "querySupplier");
            case DATA_CONTRADICTION -> List.of("queryLogistics", "queryWarehouseOperation");
            case EVIDENCE_GAP -> List.of();
            case UNDETERMINED -> List.of(
                    "queryOrderStatus", "queryLogistics", "queryWarehouseOperation", "querySupplier");
        };
    }

    private static String conclusionFor(RootCause rootCause, List<EvidenceItem> evidence) {
        return switch (rootCause) {
            case SUPPLIER_OUT_OF_STOCK -> "供应商缺货，订单尚未发货";
            case ORDER_NOT_SHIPPED -> "订单已确认，但供应商尚未发货";
            case LOGISTICS_DELAYED -> "货物在运输途中发生延迟";
            case WAREHOUSE_PENDING_INBOUND -> "货物已到仓，但仓库尚未完成入库";
            case WAREHOUSE_INBOUND_REJECTED -> "仓库入库被拒";
            case NO_ANOMALY -> "货物已到仓并完成入库，未发现异常";
            case DATA_CONTRADICTION -> "数据矛盾：物流显示已到仓，但仓库显示未入库";
            case EVIDENCE_GAP -> "证据不足：" + failedTool(evidence) + "调用失败，无法可靠推断根因";
            case UNDETERMINED -> "现有证据未发现明确异常，无法定位根因";
        };
    }

    private static String actionFor(RootCause rootCause) {
        return switch (rootCause) {
            case SUPPLIER_OUT_OF_STOCK -> "建议切换供应商或重新分配货源";
            case ORDER_NOT_SHIPPED -> "建议催促供应商发货";
            case LOGISTICS_DELAYED -> "建议联系物流承运商核实到货时间";
            case WAREHOUSE_PENDING_INBOUND -> "建议通知仓库加急入库";
            case WAREHOUSE_INBOUND_REJECTED -> "建议人工核查入库拒收原因";
            case NO_ANOMALY -> "无需处置；如客户仍有疑问可核对签收单";
            case DATA_CONTRADICTION -> "建议人工核对物流签收单与仓库入库单";
            case EVIDENCE_GAP -> "建议稍后重试；重试仍失败则人工核实供应商状态";
            case UNDETERMINED -> "建议补充订单与物流信息后人工排查";
        };
    }

    private static String failedTool(List<EvidenceItem> evidence) {
        return evidence.stream()
                .filter(item -> !item.success())
                .findFirst()
                .map(item -> item.tool() + "（" + item.summary() + "）")
                .orElse("关键工具");
    }

    private static EvidenceItem failed(String tool, RuntimeException e) {
        return new EvidenceItem(tool, false, e.getClass().getSimpleName() + ": " + e.getMessage());
    }

    // ---------- 指标辅助 ----------

    private static List<NodeMetric> appendMetric(List<NodeMetric> current, String node,
                                                 long startedAtNanos, long tokens, int toolCalls) {
        List<NodeMetric> metrics = new ArrayList<>(current);
        long durationMs = (System.nanoTime() - startedAtNanos) / 1_000_000;
        metrics.add(new NodeMetric(node, durationMs, tokens, toolCalls));
        return metrics;
    }

    /**
     * 轻量 Token 估算：无 LLM 调用时按字符数 / 4 估算，仅用于日志观测。
     */
    private static long estimateTokens(String text) {
        return text == null ? 0 : Math.max(1, text.length() / 4);
    }
}
