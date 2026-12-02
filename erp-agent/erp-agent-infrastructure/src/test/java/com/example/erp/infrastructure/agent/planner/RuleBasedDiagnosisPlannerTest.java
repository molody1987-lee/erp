package com.example.erp.infrastructure.agent.planner;

import com.example.erp.application.agent.port.DiagnosisPlanner.DiagnosisPlan;
import com.example.erp.domain.agent.diagnosis.DiagnosisIntent;
import com.example.erp.domain.agent.diagnosis.DiagnosisTool;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RuleBasedDiagnosisPlannerTest {

    private final RuleBasedDiagnosisPlanner planner = new RuleBasedDiagnosisPlanner();

    @Test
    void should_select_all_tools_when_question_is_blank() {
        DiagnosisPlan plan = planner.plan("", "PO-002");

        assertThat(plan.intent()).isEqualTo(DiagnosisIntent.DELIVERY_DIAGNOSIS);
        assertThat(plan.tools()).containsExactlyInAnyOrder(DiagnosisTool.values());
    }

    @Test
    void should_select_all_tools_when_question_mentions_delivery() {
        DiagnosisPlan plan = planner.plan("PO-002 为什么还没到货", "PO-002");

        assertThat(plan.intent()).isEqualTo(DiagnosisIntent.DELIVERY_DIAGNOSIS);
        assertThat(plan.tools()).hasSize(4);
    }

    @Test
    void should_return_out_of_scope_when_question_is_unrelated() {
        DiagnosisPlan plan = planner.plan("帮我写一首诗", "PO-002");

        assertThat(plan.intent()).isEqualTo(DiagnosisIntent.OUT_OF_SCOPE);
        assertThat(plan.tools()).isEmpty();
    }
}
