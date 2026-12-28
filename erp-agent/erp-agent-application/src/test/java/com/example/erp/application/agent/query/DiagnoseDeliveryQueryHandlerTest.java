package com.example.erp.application.agent.query;

import com.example.erp.application.agent.port.AgentRuntimeInfoPort;
import com.example.erp.application.agent.port.DeliveryDiagnosisPort;
import com.example.erp.domain.agent.diagnosis.ControlSuggestion;
import com.example.erp.domain.agent.diagnosis.RootCause;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DiagnoseDeliveryQueryHandlerTest {

    @Mock
    private DeliveryDiagnosisPort diagnosisPort;

    @Mock
    private AgentRuntimeInfoPort runtimeInfoPort;

    @InjectMocks
    private DiagnoseDeliveryQueryHandler handler;

    @Test
    void should_map_runtime_output_to_result_when_diagnosing() {
        when(diagnosisPort.diagnose(new DeliveryDiagnosisPort.Input("PO-004", 1L, "为什么延迟")))
                .thenReturn(new DeliveryDiagnosisPort.DiagnosisOutput(
                        "PO-004",
                        RootCause.LOGISTICS_DELAYED,
                        "货物在运输途中发生延迟",
                        ControlSuggestion.AUTO,
                        "建议联系物流承运商核实到货时间",
                        true,
                        List.of(new DeliveryDiagnosisPort.EvidenceItem("queryLogistics", true, "DELAYED")),
                        List.of("queryLogistics"),
                        List.of(new DeliveryDiagnosisPort.NodeMetric("collect", 3L, 12L, 4))));
        when(runtimeInfoPort.current())
                .thenReturn(new AgentRuntimeInfoPort.RuntimeInfo("rule", "RuleBasedDiagnosisPlanner",
                        "http", null, null));

        DiagnoseDeliveryResult result = handler.handle(new DiagnoseDeliveryQuery("PO-004", 1L, "为什么延迟"));

        assertThat(result.orderNo()).isEqualTo("PO-004");
        assertThat(result.rootCause()).isEqualTo("LOGISTICS_DELAYED");
        assertThat(result.controlSuggestion()).isEqualTo("AUTO");
        assertThat(result.requiresConfirmation()).isTrue();
        assertThat(result.reliedOn()).containsExactly("queryLogistics");
        assertThat(result.runtimeInfo().planner()).isEqualTo("rule");
        assertThat(result.runtimeInfo().dataSource()).isEqualTo("http");
        verify(diagnosisPort).diagnose(new DeliveryDiagnosisPort.Input("PO-004", 1L, "为什么延迟"));
    }
}
