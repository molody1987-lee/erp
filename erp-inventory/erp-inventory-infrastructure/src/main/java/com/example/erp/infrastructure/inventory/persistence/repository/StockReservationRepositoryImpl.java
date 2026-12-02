package com.example.erp.infrastructure.inventory.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.erp.domain.inventory.model.StockReservationEntity;
import com.example.erp.domain.inventory.model.StockReservationItem;
import com.example.erp.domain.inventory.model.StockReservationStatus;
import com.example.erp.domain.inventory.repository.StockReservationRepository;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockReservationItemMapper;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockReservationMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockReservationItemPO;
import com.example.erp.infrastructure.inventory.persistence.po.StockReservationPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 单据锁定记录仓储实现。
 * 多表写入（明细先删后插）由上层 Handler 的 @Transactional 保证。
 */
@Repository
@RequiredArgsConstructor
public class StockReservationRepositoryImpl implements StockReservationRepository {

    private final StockReservationMapper reservationMapper;
    private final StockReservationItemMapper itemMapper;

    @Override
    public Optional<StockReservationEntity> findByReservationNo(String reservationNo) {
        StockReservationPO po = reservationMapper.selectOne(new LambdaQueryWrapper<StockReservationPO>()
                .eq(StockReservationPO::getReservationNo, reservationNo));
        if (po == null) {
            return Optional.empty();
        }
        return Optional.of(toDomainWithItems(po));
    }

    @Override
    public Optional<StockReservationEntity> findBySource(String sourceType, Long sourceId) {
        StockReservationPO po = reservationMapper.selectOne(new LambdaQueryWrapper<StockReservationPO>()
                .eq(StockReservationPO::getSourceType, sourceType)
                .eq(StockReservationPO::getSourceId, sourceId)
                .last("LIMIT 1"));
        if (po == null) {
            return Optional.empty();
        }
        return Optional.of(toDomainWithItems(po));
    }

    @Override
    public Long save(StockReservationEntity entity) {
        StockReservationPO po = toPO(entity);
        if (po.getId() == null) {
            reservationMapper.insert(po);
        } else {
            reservationMapper.updateById(po);
        }

        Long reservationId = po.getId();

        // 明细先删后插，保证与聚合一致
        itemMapper.delete(new LambdaQueryWrapper<StockReservationItemPO>()
                .eq(StockReservationItemPO::getReservationId, reservationId));

        for (StockReservationItem item : entity.getItems()) {
            StockReservationItemPO itemPO = new StockReservationItemPO();
            itemPO.setReservationId(reservationId);
            itemPO.setProductId(item.getProductId());
            itemPO.setProductName(item.getProductName());
            itemPO.setQuantity(item.getQuantity());
            itemPO.setCreatedAt(java.time.LocalDateTime.now());
            itemPO.setUpdatedAt(java.time.LocalDateTime.now());
            itemMapper.insert(itemPO);
        }
        return reservationId;
    }

    // ======== 内部转换 ========

    private StockReservationEntity toDomainWithItems(StockReservationPO po) {
        List<StockReservationItemPO> itemPOs = itemMapper.selectList(
                new LambdaQueryWrapper<StockReservationItemPO>()
                        .eq(StockReservationItemPO::getReservationId, po.getId()));

        List<StockReservationItem> items = itemPOs.stream()
                .map(ip -> new StockReservationItem(ip.getProductId(), ip.getProductName(), ip.getQuantity()))
                .toList();

        StockReservationEntity entity = StockReservationEntity.reconstruct(
                po.getId(), po.getReservationNo(), po.getSourceType(), po.getSourceId(), po.getSourceNo(),
                po.getWarehouseId(), po.getTotalQuantity(),
                StockReservationStatus.valueOf(po.getStatus()),
                po.getExpireAt(), po.getLockBy(), po.getLockAt(),
                po.getCancelBy(), po.getCancelAt(), po.getCancelReason(),
                po.getConfirmBy(), po.getConfirmAt(),
                po.getVersion(), po.getCreatedAt(), po.getUpdatedAt());
        entity.setItems(items);
        return entity;
    }

    private StockReservationPO toPO(StockReservationEntity entity) {
        StockReservationPO po = new StockReservationPO();
        po.setId(entity.getId());
        po.setReservationNo(entity.getReservationNo());
        po.setSourceType(entity.getSourceType());
        po.setSourceId(entity.getSourceId());
        po.setSourceNo(entity.getSourceNo());
        po.setWarehouseId(entity.getWarehouseId());
        po.setTotalQuantity(entity.getTotalQuantity());
        po.setStatus(entity.getStatus().name());
        po.setExpireAt(entity.getExpireAt());
        po.setLockBy(entity.getLockBy());
        po.setLockAt(entity.getLockAt());
        po.setCancelBy(entity.getCancelBy());
        po.setCancelAt(entity.getCancelAt());
        po.setCancelReason(entity.getCancelReason());
        po.setConfirmBy(entity.getConfirmBy());
        po.setConfirmAt(entity.getConfirmAt());
        po.setVersion(entity.getVersion());
        po.setCreatedAt(entity.getCreatedAt());
        po.setUpdatedAt(entity.getUpdatedAt());
        return po;
    }
}
