package com.example.erp.interfaces.agent.response;

import java.util.List;

/**
 * 到货异常诊断响应。
 */
public record DiagnoseDeliveryResponse(
        String orderNo,
        String rootCause,
        String conclusion,
        String controlSuggestion,
        String suggestedAction,
        boolean requiresConfirmation,
        List<EvidenceItem> evidence,
        List<String> reliedOn,
        List<NodeMetric> nodeMetrics
) {

    public record EvidenceItem(String tool, boolean success, String summary) {
    }

    public record NodeMetric(String node, long durationMs, long tokensEstimated, int toolCalls) {
    }
}
