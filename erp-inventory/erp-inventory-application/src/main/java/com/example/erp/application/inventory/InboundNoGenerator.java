package com.example.erp.application.inventory;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 入库单号生成器：SI + yyyyMMdd + 6 位自增序号。
 *
 * 单例进程内生成；多实例部署时建议接入分布式 ID 服务。
 */
@Component
public class InboundNoGenerator {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private volatile String currentDate;
    private final AtomicInteger sequence = new AtomicInteger(0);

    public synchronized String next() {
        String today = LocalDate.now().format(FMT);
        if (!today.equals(currentDate)) {
            currentDate = today;
            sequence.set(0);
        }
        int seq = sequence.incrementAndGet();
        return "SI" + today + String.format("%06d", seq);
    }
}
