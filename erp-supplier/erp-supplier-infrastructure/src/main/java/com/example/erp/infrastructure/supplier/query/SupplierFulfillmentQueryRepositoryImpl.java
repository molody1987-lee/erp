package com.example.erp.infrastructure.supplier.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.erp.application.supplier.query.SupplierFulfillmentQueryRepository;
import com.example.erp.application.supplier.query.SupplierFulfillmentView;
import com.example.erp.domain.supplier.exception.SupplierUnavailableException;
import com.example.erp.domain.supplier.model.SupplierFulfillmentStatus;
import com.example.erp.infrastructure.supplier.persistence.mapper.SupplierFulfillmentMapper;
import com.example.erp.infrastructure.supplier.persistence.po.SupplierFulfillmentPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 供应商履约查询仓储实现。
 *
 * 当数据状态为 UNAVAILABLE 时抛异常，由接口层转换为 503，供调用方走证据缺口分支。
 */
@Repository
@RequiredArgsConstructor
public class SupplierFulfillmentQueryRepositoryImpl implements SupplierFulfillmentQueryRepository {

    private final SupplierFulfillmentMapper mapper;

    @Override
    public Optional<SupplierFulfillmentView> findByOrderNo(String orderNo) {
        SupplierFulfillmentPO po = mapper.selectOne(
                new LambdaQueryWrapper<SupplierFulfillmentPO>()
                        .eq(SupplierFulfillmentPO::getOrderNo, orderNo));
        if (po == null) {
            return Optional.empty();
        }
        if (SupplierFulfillmentStatus.UNAVAILABLE.name().equals(po.getStatus())) {
            throw new SupplierUnavailableException("供应商服务返回 503");
        }
        return Optional.of(new SupplierFulfillmentView(
                po.getOrderNo(),
                po.getSupplierCode(),
                po.getSupplierName(),
                SupplierFulfillmentStatus.valueOf(po.getStatus()),
                po.getLastResponseAt()));
    }
}
