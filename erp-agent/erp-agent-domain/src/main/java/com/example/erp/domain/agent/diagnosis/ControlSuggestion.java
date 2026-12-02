package com.example.erp.domain.agent.diagnosis;

/**
 * 控制建议（证据门禁的输出）。
 */
public enum ControlSuggestion {
    /** 信息完整，可自动处置 */
    AUTO,
    /** 信息基本完整，建议人工确认 */
    HUMAN,
    /** 证据不足，禁止自动处置 */
    BLOCK
}
