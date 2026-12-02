package com.example.erp.application.order;

import com.example.erp.application.order.port.OrderNoSequencePort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 销售订单号生成器：SO + yyyyMMdd + 6 位序号。
 *
 * 序号从数据库已存在的最大订单号推导，应用重启后不会从 0 重新开始。
 * synchronized 保证单实例内并发生成不重号；多实例部署时仍建议接入分布式 ID 服务。
 */
@Component
@RequiredArgsConstructor
public class OrderNoGenerator {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final OrderNoSequencePort sequencePort;

    public synchronized String next() {
        String prefix = "SO" + LocalDate.now().format(FMT);
        int sequence = sequencePort.nextSequence(prefix);
        return prefix + String.format("%06d", sequence);
    }
}
