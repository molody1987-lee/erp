package com.example.erp.infrastructure.agent.runtime;

import com.example.erp.application.agent.port.DeliveryDiagnosisPort.EvidenceItem;
import com.example.erp.application.agent.port.DeliveryDiagnosisPort.NodeMetric;

import java.util.List;

/**
 * 单次诊断的审计记录：按 traceId 落盘，用于事后回放与统计。
 *
 * <p>字段覆盖一次诊断的全部可观测信息：输入、实际生效配置、证据链、结论、耗时与 token。
 */
public record DiagnosisAuditRecord(
        String timestamp,
        String traceId,
        String orderNo,
        String question,
        String planner,
        String plannerBean,
        String dataSource,
        String model,
        String promptVersion,
        String rootCause,
        String control,
        String conclusion,
        String suggestedAction,
        boolean requiresConfirmation,
        List<EvidenceItem> evidence,
        List<String> reliedOn,
        List<NodeMetric> nodeMetrics,
        long durationMs,
        long tokensEstimated
) {
}
