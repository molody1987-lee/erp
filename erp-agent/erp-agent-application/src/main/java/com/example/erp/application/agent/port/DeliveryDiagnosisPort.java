package com.example.erp.application.agent.port;

import com.example.erp.domain.agent.diagnosis.ControlSuggestion;
import com.example.erp.domain.agent.diagnosis.RootCause;

import java.util.List;

/**
 * 到货异常诊断端口（出站端口）。
 *
 * 应用层只依赖该接口；LangChain4j 工具与 LangGraph4j 状态图位于 infrastructure 模块。
 */
public interface DeliveryDiagnosisPort {

    DiagnosisOutput diagnose(Input input);

    record Input(String orderNo, Long operatorId, String question) {
    }

    record DiagnosisOutput(
            String orderNo,
            RootCause rootCause,
            String conclusion,
            ControlSuggestion controlSuggestion,
            String suggestedAction,
            boolean requiresConfirmation,
            List<EvidenceItem> evidence,
            List<String> reliedOn,
            List<NodeMetric> nodeMetrics
    ) {
    }

    /**
     * 证据链单项：工具名、是否成功、返回结果摘要。
     */
    record EvidenceItem(String tool, boolean success, String summary) implements java.io.Serializable {
    }

    /**
     * 节点指标：耗时、Token 估算、工具调用次数。
     */
    record NodeMetric(String node, long durationMs, long tokensEstimated, int toolCalls)
            implements java.io.Serializable {
    }
}
