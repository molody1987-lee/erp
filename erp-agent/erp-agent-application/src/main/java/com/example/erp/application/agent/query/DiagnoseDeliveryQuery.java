package com.example.erp.application.agent.query;

/**
 * 到货异常诊断查询。
 *
 * @param question 用户原始问题（可空；为空时默认做完整诊断）
 */
public record DiagnoseDeliveryQuery(String orderNo, Long operatorId, String question) {
}
