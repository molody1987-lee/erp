package com.example.erp.infrastructure.agent.graph;

import com.example.erp.application.agent.port.DeliveryDiagnosisPort.EvidenceItem;
import com.example.erp.application.agent.port.DeliveryDiagnosisPort.NodeMetric;
import com.example.erp.domain.agent.diagnosis.ControlSuggestion;
import com.example.erp.domain.agent.diagnosis.DeliveryFacts;
import com.example.erp.domain.agent.diagnosis.RootCause;
import org.bsc.langgraph4j.state.AgentState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 到货诊断图状态。
 */
public class DiagnosisState extends AgentState {

    public DiagnosisState(Map<String, Object> initData) {
        super(initData);
    }

    public String orderNo() {
        return this.<String>value("orderNo").orElse("");
    }

    /** 调用链 traceId，由入口写入，节点内恢复到 MDC 后用于日志与 Feign 透传 */
    public String traceId() {
        return this.<String>value("traceId").orElse("");
    }

    public String question() {
        return this.<String>value("question").orElse("");
    }

    public boolean outOfScope() {
        return this.<Boolean>value("outOfScope").orElse(false);
    }

    public Long operatorId() {
        return this.<Long>value("operatorId").orElse(0L);
    }

    public DeliveryFacts facts() {
        return this.<DeliveryFacts>value("facts").orElse(null);
    }

    public boolean evidenceGap() {
        return this.<Boolean>value("evidenceGap").orElse(false);
    }

    public boolean contradiction() {
        return this.<Boolean>value("contradiction").orElse(false);
    }

    public List<EvidenceItem> evidence() {
        return this.<List<EvidenceItem>>value("evidence").orElseGet(ArrayList::new);
    }

    public RootCause rootCause() {
        return this.<RootCause>value("rootCause").orElse(RootCause.UNDETERMINED);
    }

    public ControlSuggestion control() {
        return this.<ControlSuggestion>value("control").orElse(ControlSuggestion.BLOCK);
    }

    public String conclusion() {
        return this.<String>value("conclusion").orElse("");
    }

    public String suggestedAction() {
        return this.<String>value("suggestedAction").orElse("");
    }

    public List<String> reliedOn() {
        return this.<List<String>>value("reliedOn").orElseGet(ArrayList::new);
    }

    public List<NodeMetric> metrics() {
        return this.<List<NodeMetric>>value("metrics").orElseGet(ArrayList::new);
    }

    public String answer() {
        return this.<String>value("answer").orElse("");
    }
}
