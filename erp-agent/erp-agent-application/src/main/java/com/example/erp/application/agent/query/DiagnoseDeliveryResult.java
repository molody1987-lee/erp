package com.example.erp.application.agent.query;

import com.example.erp.application.agent.port.AgentRuntimeInfoPort;
import com.example.erp.application.agent.port.DeliveryDiagnosisPort;

import java.util.List;

/**
 * 诊断结果。
 *
 * @param rootCause            根因
 * @param conclusion           结论文本
 * @param controlSuggestion    AUTO / HUMAN / BLOCK
 * @param suggestedAction      建议处置动作（仅建议，不执行）
 * @param requiresConfirmation 处置前是否必须人工确认
 * @param evidence             证据链：调用了哪些工具、结果如何
 * @param reliedOn             结论依赖的证据项
 * @param nodeMetrics          每节点耗时、Token 估算、工具调用次数
 * @param runtimeInfo          实际生效的运行时配置（planner / dataSource / model）
 */
public record DiagnoseDeliveryResult(
        String orderNo,
        String rootCause,
        String conclusion,
        String controlSuggestion,
        String suggestedAction,
        boolean requiresConfirmation,
        List<DeliveryDiagnosisPort.EvidenceItem> evidence,
        List<String> reliedOn,
        List<DeliveryDiagnosisPort.NodeMetric> nodeMetrics,
        AgentRuntimeInfoPort.RuntimeInfo runtimeInfo
) {
}
