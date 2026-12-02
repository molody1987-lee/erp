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
        return value("orderNo", "");
    }

    public String question() {
        return value("question", "");
    }

    public boolean outOfScope() {
        return this.<Boolean>value("outOfScope", false);
    }

    public Long operatorId() {
        return this.<Long>value("operatorId", 0L);
    }

    public DeliveryFacts facts() {
        return this.<DeliveryFacts>value("facts", null);
    }

    public boolean evidenceGap() {
        return this.<Boolean>value("evidenceGap", false);
    }

    public boolean contradiction() {
        return this.<Boolean>value("contradiction", false);
    }

    public List<EvidenceItem> evidence() {
        return this.<List<EvidenceItem>>value("evidence", new ArrayList<EvidenceItem>());
    }

    public RootCause rootCause() {
        return this.<RootCause>value("rootCause", RootCause.UNDETERMINED);
    }

    public ControlSuggestion control() {
        return this.<ControlSuggestion>value("control", ControlSuggestion.BLOCK);
    }

    public String conclusion() {
        return value("conclusion", "");
    }

    public String suggestedAction() {
        return value("suggestedAction", "");
    }

    public List<String> reliedOn() {
        return this.<List<String>>value("reliedOn", new ArrayList<String>());
    }

    public List<NodeMetric> metrics() {
        return this.<List<NodeMetric>>value("metrics", new ArrayList<NodeMetric>());
    }

    public String answer() {
        return value("answer", "");
    }
}
