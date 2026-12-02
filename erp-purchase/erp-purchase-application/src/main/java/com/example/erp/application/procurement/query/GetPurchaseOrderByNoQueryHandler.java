package com.example.erp.application.procurement.query;

import com.example.erp.domain.procurement.exception.PurchaseOrderNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 按采购单号查询采购单。
 */
@Component
@RequiredArgsConstructor
public class GetPurchaseOrderByNoQueryHandler {

    private final PurchaseOrderQueryRepository queryRepository;

    public PurchaseOrderView handle(GetPurchaseOrderByNoQuery query) {
        return queryRepository.findByOrderNo(query.orderNo())
                .orElseThrow(() -> new PurchaseOrderNotFoundException(
                        "采购单不存在：" + query.orderNo()));
    }
}
