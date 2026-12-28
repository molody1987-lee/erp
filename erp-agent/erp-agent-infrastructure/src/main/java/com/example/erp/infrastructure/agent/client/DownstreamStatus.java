package com.example.erp.infrastructure.agent.client;

/**
 * 下游状态字符串 → 领域枚举的统一转换。
 *
 * 空值或无法识别的状态值一律抛出，由诊断图转为证据缺口；
 * 禁止静默降级成某个业务状态，否则下游改状态名会被判成业务结论。
 */
final class DownstreamStatus {

    private DownstreamStatus() {
    }

    static <E extends Enum<E>> E parse(Class<E> type, String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalStateException("下游返回空状态：" + field);
        }
        try {
            return Enum.valueOf(type, raw);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("下游返回未知状态：" + field + "=" + raw, e);
        }
    }
}
