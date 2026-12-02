package com.example.erp.infrastructure.agent.planner;

import com.example.erp.application.agent.port.DiagnosisPlanner;
import com.example.erp.domain.agent.diagnosis.DiagnosisIntent;
import com.example.erp.domain.agent.diagnosis.DiagnosisTool;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 规则版诊断规划器：未配置模型或模型调用失败时的降级方案。
 */
public class RuleBasedDiagnosisPlanner implements DiagnosisPlanner {

    private static final List<String> DELIVERY_KEYWORDS = List.of(
            "到货", "物流", "发货", "入库", "供应商", "订单", "采购",
            "签收", "运输", "延迟", "缺货", "po", "so");

    @Override
    public DiagnosisPlan plan(String question, String orderNo) {
        if (question == null || question.isBlank()) {
            return new DiagnosisPlan(DiagnosisIntent.DELIVERY_DIAGNOSIS, allTools(), orderNo);
        }
        String text = question.toLowerCase(Locale.ROOT);
        boolean related = DELIVERY_KEYWORDS.stream().anyMatch(text::contains);
        return related
                ? new DiagnosisPlan(DiagnosisIntent.DELIVERY_DIAGNOSIS, allTools(), orderNo)
                : new DiagnosisPlan(DiagnosisIntent.OUT_OF_SCOPE, Set.of(), orderNo);
    }

    private static Set<DiagnosisTool> allTools() {
        return EnumSet.allOf(DiagnosisTool.class);
    }
}
