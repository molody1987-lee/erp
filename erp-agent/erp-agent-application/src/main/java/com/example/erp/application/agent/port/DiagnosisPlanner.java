package com.example.erp.application.agent.port;

import com.example.erp.domain.agent.diagnosis.DiagnosisIntent;
import com.example.erp.domain.agent.diagnosis.DiagnosisTool;

import java.util.Set;

/**
 * 诊断规划端口：判断问题意图并选择需要调用的工具。
 *
 * 生产实现可接真实模型；未配置模型时使用规则降级。
 */
public interface DiagnosisPlanner {

    DiagnosisPlan plan(String question, String orderNo);

    record DiagnosisPlan(DiagnosisIntent intent, Set<DiagnosisTool> tools, String orderNo) {
    }
}
