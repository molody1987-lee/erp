package com.example.erp.application.order.port;

/**
 * 订单号序号端口（出站端口）。
 *
 * 应用层不直接访问数据库，序号来源由 infrastructure 模块实现。
 */
public interface OrderNoSequencePort {

    /**
     * 返回给定前缀下的下一个可用序号（从 1 开始）。
     *
     * 实现必须基于已持久化的数据，保证应用重启后不会重复。
     *
     * @param prefix 订单号前缀，例如 SO20261111
     */
    int nextSequence(String prefix);
}
