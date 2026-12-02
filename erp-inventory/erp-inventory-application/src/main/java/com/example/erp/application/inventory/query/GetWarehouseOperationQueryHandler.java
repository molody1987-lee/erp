package com.example.erp.application.inventory.query;

import com.example.erp.domain.inventory.exception.StockInboundNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 按来源采购单号查询仓库作业状态。
 */
@Component
@RequiredArgsConstructor
public class GetWarehouseOperationQueryHandler {

    private final StockInboundQueryRepository queryRepository;

    public WarehouseOperationView handle(GetWarehouseOperationQuery query) {
        return queryRepository.findOperationBySourceOrderNo(query.orderNo())
                .orElseThrow(() -> new StockInboundNotFoundException(
                        "仓库作业记录不存在：" + query.orderNo()));
    }
}
