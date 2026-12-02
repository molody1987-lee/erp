package com.example.erp.infrastructure.order.persistence;

import com.example.erp.application.order.port.OrderNoSequencePort;
import com.example.erp.infrastructure.order.persistence.mapper.SalesOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * {@link OrderNoSequencePort} 的数据库实现：从 t_sales_order 已有最大单号推导下一个序号。
 *
 * 由于 uk_order_no 唯一索引，重启后可从历史数据继续编号，不会与已存在订单冲突。
 */
@Component
@RequiredArgsConstructor
public class OrderNoSequenceAdapter implements OrderNoSequencePort {

    private final SalesOrderMapper salesOrderMapper;

    @Override
    public int nextSequence(String prefix) {
        String maxOrderNo = salesOrderMapper.selectMaxOrderNoByPrefix(prefix);
        if (maxOrderNo == null || maxOrderNo.length() <= prefix.length()) {
            return 1;
        }
        String sequencePart = maxOrderNo.substring(prefix.length());
        if (sequencePart.isEmpty() || !sequencePart.chars().allMatch(Character::isDigit)) {
            return 1;
        }
        return Integer.parseInt(sequencePart) + 1;
    }
}
