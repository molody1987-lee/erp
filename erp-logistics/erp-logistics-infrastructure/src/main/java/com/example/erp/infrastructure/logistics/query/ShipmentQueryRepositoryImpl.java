package com.example.erp.infrastructure.logistics.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.erp.application.logistics.query.ShipmentQueryRepository;
import com.example.erp.application.logistics.query.ShipmentView;
import com.example.erp.domain.logistics.model.ShipmentStatus;
import com.example.erp.infrastructure.logistics.persistence.mapper.ShipmentMapper;
import com.example.erp.infrastructure.logistics.persistence.po.ShipmentPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 物流查询仓储实现：直接查库并映射为 View。
 */
@Repository
@RequiredArgsConstructor
public class ShipmentQueryRepositoryImpl implements ShipmentQueryRepository {

    private final ShipmentMapper shipmentMapper;

    @Override
    public Optional<ShipmentView> findByOrderNo(String orderNo) {
        ShipmentPO po = shipmentMapper.selectOne(
                new LambdaQueryWrapper<ShipmentPO>().eq(ShipmentPO::getOrderNo, orderNo));
        if (po == null) {
            return Optional.empty();
        }
        return Optional.of(new ShipmentView(
                po.getOrderNo(),
                po.getTrackingNo(),
                ShipmentStatus.valueOf(po.getStatus()),
                po.getLastNode(),
                po.getUpdatedAt()));
    }
}
