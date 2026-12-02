package com.example.erp.domain.inventory.model;

/**
 * 库存流水变更类型枚举。
 *
 * RESERVE  —— 锁定（可用 → 锁定，locked += delta）
 * RELEASE  —— 释放（锁定 → 可用，locked -= delta）
 * DEDUCT   —— 锁定后实扣（quantity -= delta, locked -= delta）
 * INCREASE —— 入库累加（quantity += delta，locked 不变）
 * DECREASE —— 直接扣减（quantity -= delta，locked 不变）
 * EXPIRE   —— 超时释放（定时任务触发，locked -= delta）
 */
public enum StockFlowChangeType {
    RESERVE,
    RELEASE,
    DEDUCT,
    INCREASE,
    DECREASE,
    EXPIRE;

    /**
     * 校验枚举值合法性（从外部字符串解析时用）。
     */
    public static StockFlowChangeType of(String value) {
        if (value == null) {
            throw new IllegalArgumentException("库存流水变更类型不能为空");
        }
        try {
            return StockFlowChangeType.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("未知的库存流水变更类型：" + value);
        }
    }
}
