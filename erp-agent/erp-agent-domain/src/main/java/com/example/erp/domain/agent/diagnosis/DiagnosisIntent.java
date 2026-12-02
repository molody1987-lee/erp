package com.example.erp.domain.agent.diagnosis;

/**
 * 模型对用户问题的分类结果。
 */
public enum DiagnosisIntent {
    /** 与到货异常诊断相关 */
    DELIVERY_DIAGNOSIS,
    /** 与到货诊断无关 */
    OUT_OF_SCOPE
}
