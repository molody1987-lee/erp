package com.example.erp.infrastructure.agent.runtime;

import com.example.erp.application.agent.port.DeliveryDiagnosisPort;
import com.example.erp.infrastructure.agent.graph.DeliveryDiagnosisGraph;
import com.example.erp.infrastructure.agent.graph.DiagnosisState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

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
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryDiagnosisAdapter implements DeliveryDiagnosisPort {

    private final DeliveryDiagnosisGraph graph;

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

        return new DiagnosisOutput(
                input.orderNo(),
                state.rootCause(),
                state.conclusion(),
                state.control(),
                state.suggestedAction(),
                true,
                state.evidence(),
                state.reliedOn(),
                state.metrics());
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
