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
        List<NodeMetric> nodeMetrics,
        RuntimeMeta meta
) {

    public record EvidenceItem(String tool, boolean success, String summary) {
    }

    public record NodeMetric(String node, long durationMs, long tokensEstimated, int toolCalls) {
    }

    /**
     * 实际生效的运行时配置，评测脚本据此记录基线，避免把命令行参数当成事实。
     */
    public record RuntimeMeta(String planner, String plannerBean, String dataSource, String model,
                              String promptVersion) {
    }
}
