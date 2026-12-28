package com.example.erp.application.agent.query;

import com.example.erp.application.agent.port.AgentRuntimeInfoPort;
import com.example.erp.application.agent.port.DeliveryDiagnosisPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 到货异常诊断处理器：只做编排，不感知任何 AI 框架类型。
 */
@Component
@RequiredArgsConstructor
public class DiagnoseDeliveryQueryHandler {

    private final DeliveryDiagnosisPort diagnosisPort;
    private final AgentRuntimeInfoPort runtimeInfoPort;

    public DiagnoseDeliveryResult handle(DiagnoseDeliveryQuery query) {
        DeliveryDiagnosisPort.DiagnosisOutput output =
                diagnosisPort.diagnose(new DeliveryDiagnosisPort.Input(
                        query.orderNo(), query.operatorId(), query.question()));

        return new DiagnoseDeliveryResult(
                output.orderNo(),
                output.rootCause().name(),
                output.conclusion(),
                output.controlSuggestion().name(),
                output.suggestedAction(),
                output.requiresConfirmation(),
                output.evidence(),
                output.reliedOn(),
                output.nodeMetrics(),
                runtimeInfoPort.current());
    }
}
