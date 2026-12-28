package com.example.erp.infrastructure.agent.runtime;

import com.example.erp.application.agent.port.AgentRuntimeInfoPort;
import com.example.erp.application.agent.port.DeliveryDiagnosisPort;
import com.example.erp.infrastructure.agent.graph.DeliveryDiagnosisGraph;
import com.example.erp.infrastructure.agent.graph.DiagnosisState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * {@link DeliveryDiagnosisPort} 的 LangGraph4j 实现。
 *
 * 负责执行状态图，并输出结构化日志：
 * <ul>
 *   <li>{@code agent.node}：每节点耗时、Token 估算、工具调用次数</li>
 *   <li>{@code agent.tool}：每次工具调用的结果</li>
 *   <li>{@code agent.result}：最终根因与控制建议</li>
 * </ul>
 * 同时按 traceId 追加一行审计记录，供事后回放与统计。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryDiagnosisAdapter implements DeliveryDiagnosisPort {

    private final DeliveryDiagnosisGraph graph;
    private final AgentRuntimeInfoPort runtimeInfoPort;
    private final DiagnosisAuditRecorder auditRecorder;

    @Override
    public DiagnosisOutput diagnose(Input input) {
        // 图节点运行在独立线程池上，MDC 不会自动传递，需随初始状态带入
        String traceId = MDC.get("traceId");
        DiagnosisState state = graph.invoke(Map.of(
                "orderNo", input.orderNo(),
                "operatorId", input.operatorId() == null ? 0L : input.operatorId(),
                "question", input.question() == null ? "" : input.question(),
                "traceId", traceId == null ? "" : traceId,
                "evidence", new ArrayList<EvidenceItem>(),
                "metrics", new ArrayList<NodeMetric>()));

        logMetrics(input.orderNo(), state.metrics());
        logEvidence(input.orderNo(), state.evidence());
        log.info("agent.result orderNo={} rootCause={} control={} reliedOn={} requiresConfirmation={}",
                input.orderNo(), state.rootCause(), state.control(), state.reliedOn(), true);

        DiagnosisOutput output = new DiagnosisOutput(
                input.orderNo(),
                state.rootCause(),
                state.conclusion(),
                state.control(),
                state.suggestedAction(),
                true,
                state.evidence(),
                state.reliedOn(),
                state.metrics());

        auditRecorder.record(toAuditRecord(traceId, input, output));
        return output;
    }

    private DiagnosisAuditRecord toAuditRecord(String traceId, Input input, DiagnosisOutput output) {
        AgentRuntimeInfoPort.RuntimeInfo runtimeInfo = runtimeInfoPort.current();
        return new DiagnosisAuditRecord(
                Instant.now().toString(),
                traceId == null ? "" : traceId,
                input.orderNo(),
                input.question() == null ? "" : input.question(),
                runtimeInfo.planner(),
                runtimeInfo.plannerBean(),
                runtimeInfo.dataSource(),
                runtimeInfo.model(),
                runtimeInfo.promptVersion(),
                output.rootCause().name(),
                output.controlSuggestion().name(),
                output.conclusion(),
                output.suggestedAction(),
                output.requiresConfirmation(),
                output.evidence(),
                output.reliedOn(),
                output.nodeMetrics(),
                output.nodeMetrics().stream().mapToLong(NodeMetric::durationMs).sum(),
                output.nodeMetrics().stream().mapToLong(NodeMetric::tokensEstimated).sum());
    }

    private static void logMetrics(String orderNo, List<NodeMetric> metrics) {
        for (NodeMetric metric : metrics) {
            log.info("agent.node orderNo={} node={} durationMs={} tokensEstimated={} toolCalls={}",
                    orderNo, metric.node(), metric.durationMs(), metric.tokensEstimated(), metric.toolCalls());
        }
    }

    private static void logEvidence(String orderNo, List<EvidenceItem> evidence) {
        for (EvidenceItem item : evidence) {
            log.info("agent.tool orderNo={} tool={} success={} result={}",
                    orderNo, item.tool(), item.success(), item.summary());
        }
    }
}
