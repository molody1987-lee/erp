package com.example.erp.infrastructure.agent.graph;

import com.example.erp.application.agent.port.DeliveryDiagnosisPort.EvidenceItem;
import com.example.erp.application.agent.port.DeliveryDiagnosisPort.NodeMetric;
import com.example.erp.domain.agent.diagnosis.ControlSuggestion;
import com.example.erp.domain.agent.diagnosis.RootCause;
import com.example.erp.infrastructure.agent.planner.RuleBasedDiagnosisPlanner;
import com.example.erp.infrastructure.agent.tool.DeliveryQueryTools;
import com.example.erp.infrastructure.agent.tool.FakeDeliveryDataSource;
import com.example.erp.infrastructure.agent.tool.LogisticsView;
import dev.langchain4j.agent.tool.ToolSpecifications;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 纯 JUnit，验证四个节点与三个兜底分支。
 */
class DeliveryDiagnosisGraphTest {

    private final DeliveryQueryTools tools = new DeliveryQueryTools(new FakeDeliveryDataSource());
    private final DeliveryDiagnosisGraph graph =
            new DeliveryDiagnosisGraph(tools, new RuleBasedDiagnosisPlanner());

    @Test
    void should_mark_evidence_gap_when_supplier_unavailable() {
        DiagnosisState state = diagnose("PO-001");

        assertThat(state.rootCause()).isEqualTo(RootCause.EVIDENCE_GAP);
        assertThat(state.control()).isEqualTo(ControlSuggestion.BLOCK);
        assertThat(state.reliedOn()).isEmpty();
        assertThat(state.evidence())
                .anyMatch(item -> item.tool().equals("querySupplier") && !item.success());
        // 证据缺口分支跳过根因判断
        assertThat(state.metrics()).extracting(NodeMetric::node)
                .containsExactly("collect", "gate", "output");
    }

    @Test
    void should_mark_block_when_logistics_and_warehouse_contradict() {
        DiagnosisState state = diagnose("PO-002");

        assertThat(state.rootCause()).isEqualTo(RootCause.DATA_CONTRADICTION);
        assertThat(state.control()).isEqualTo(ControlSuggestion.BLOCK);
        assertThat(state.reliedOn()).containsExactly("queryLogistics", "queryWarehouseOperation");
        assertThat(state.metrics()).extracting(NodeMetric::node)
                .containsExactly("collect", "judge", "gate", "output");
    }

    @Test
    void should_locate_supplier_root_cause_when_supplier_out_of_stock() {
        DiagnosisState state = diagnose("PO-003");

        assertThat(state.rootCause()).isEqualTo(RootCause.SUPPLIER_OUT_OF_STOCK);
        assertThat(state.control()).isEqualTo(ControlSuggestion.AUTO);
        assertThat(state.reliedOn()).containsExactly("querySupplier");
        assertThat(state.conclusion()).contains("供应商缺货");
    }

    @Test
    void should_locate_logistics_root_cause_when_logistics_delayed() {
        DiagnosisState state = diagnose("PO-004");

        assertThat(state.rootCause()).isEqualTo(RootCause.LOGISTICS_DELAYED);
        assertThat(state.control()).isEqualTo(ControlSuggestion.AUTO);
        assertThat(state.reliedOn()).containsExactly("queryLogistics");
    }

    @Test
    void should_return_human_when_no_anomaly_found() {
        DiagnosisState state = diagnose("PO-009");

        assertThat(state.rootCause()).isEqualTo(RootCause.UNDETERMINED);
        assertThat(state.control()).isEqualTo(ControlSuggestion.HUMAN);
        assertThat(state.conclusion()).contains("无法定位根因");
    }

    @Test
    void should_record_metrics_for_every_node() {
        DiagnosisState state = diagnose("PO-004");

        assertThat(state.metrics()).hasSize(4);
        assertThat(state.metrics()).allSatisfy(metric ->
                assertThat(metric.durationMs()).isGreaterThanOrEqualTo(0));
        assertThat(state.metrics().getFirst().toolCalls()).isEqualTo(4);
    }

    @Test
    void should_skip_tools_and_return_human_when_question_is_out_of_scope() {
        DiagnosisState state = graph.invoke(Map.of(
                "orderNo", "PO-002",
                "operatorId", 1L,
                "question", "今天天气怎么样",
                "evidence", new ArrayList<EvidenceItem>(),
                "metrics", new ArrayList<NodeMetric>()));

        assertThat(state.rootCause()).isEqualTo(RootCause.UNDETERMINED);
        assertThat(state.control()).isEqualTo(ControlSuggestion.HUMAN);
        assertThat(state.conclusion()).contains("无关");
        assertThat(state.evidence()).extracting(EvidenceItem::tool).containsExactly("planner");
        // 未调用任何下游工具
        assertThat(state.metrics()).extracting(NodeMetric::node)
                .containsExactly("collect", "gate", "output");
        assertThat(state.metrics().getFirst().toolCalls()).isZero();
    }

    @Test
    void should_discover_four_langchain4j_tools() {
        assertThat(ToolSpecifications.toolSpecificationsFrom(tools))
                .as("@Tool 工具应能被 LangChain4j 识别")
                .hasSize(4);
    }

    @Test
    void should_mark_evidence_gap_when_downstream_status_is_unknown() {
        DeliveryQueryTools unknownStatusTools = new DeliveryQueryTools(new FakeDeliveryDataSource() {
            @Override
            public LogisticsView logistics(String orderNo) {
                throw new IllegalStateException("下游返回未知状态：logistics=UNKNOWN_STATE");
            }
        });
        DeliveryDiagnosisGraph unknownStatusGraph =
                new DeliveryDiagnosisGraph(unknownStatusTools, new RuleBasedDiagnosisPlanner());

        DiagnosisState state = unknownStatusGraph.invoke(Map.of(
                "orderNo", "PO-004",
                "operatorId", 1L,
                "question", "查一下 PO-004 为什么还没到货",
                "evidence", new ArrayList<EvidenceItem>(),
                "metrics", new ArrayList<NodeMetric>()));

        assertThat(state.rootCause()).isEqualTo(RootCause.EVIDENCE_GAP);
        assertThat(state.control()).isEqualTo(ControlSuggestion.BLOCK);
        assertThat(state.evidence())
                .anyMatch(item -> item.tool().equals("queryLogistics") && !item.success());
    }

    private DiagnosisState diagnose(String orderNo) {
        return graph.invoke(Map.of(
                "orderNo", orderNo,
                "operatorId", 1L,
                "question", "查一下 " + orderNo + " 为什么还没到货",
                "evidence", new ArrayList<EvidenceItem>(),
                "metrics", new ArrayList<NodeMetric>()));
    }
}
