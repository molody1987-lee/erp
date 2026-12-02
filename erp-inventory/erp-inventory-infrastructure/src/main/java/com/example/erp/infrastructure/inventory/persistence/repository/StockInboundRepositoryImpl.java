package com.example.erp.infrastructure.inventory.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.erp.domain.inventory.model.StockInboundEntity;
import com.example.erp.domain.inventory.model.StockInboundItem;
import com.example.erp.domain.inventory.model.StockInboundStatus;
import com.example.erp.domain.inventory.repository.StockInboundRepository;
import com.example.erp.infrastructure.inventory.persistence.converter.StockInboundPersistenceConverter;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockInboundItemMapper;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockInboundMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockInboundItemPO;
import com.example.erp.infrastructure.inventory.persistence.po.StockInboundPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 入库单仓储实现：负责聚合与 PO 的编排。
 * 多表写入（明细先删后插）在同一事务内完成（由上层 Handler 的 @Transactional 保证）。
 */
@Repository
@RequiredArgsConstructor
public class StockInboundRepositoryImpl implements StockInboundRepository {

    private final StockInboundMapper inboundMapper;
    private final StockInboundItemMapper itemMapper;
    private final StockInboundPersistenceConverter converter;

    @Override
    public Optional<StockInboundEntity> findById(Long id) {
        StockInboundPO po = inboundMapper.selectById(id);
        if (po == null) {
            return Optional.empty();
        }

        List<StockInboundItemPO> itemPOs = itemMapper.selectList(
                new LambdaQueryWrapper<StockInboundItemPO>()
                        .eq(StockInboundItemPO::getInboundId, id));

        List<StockInboundItem> items = itemPOs.stream()
                .map(this::toDomainItem)
                .toList();

        StockInboundEntity entity = StockInboundEntity.reconstruct(
                po.getId(),
                po.getOrderNo(),
                po.getSupplierId(),
                po.getSupplierName(),
                po.getWarehouseId(),
                StockInboundStatus.valueOf(po.getStatus()),
                items,
                po.getTotalAmount(),
                po.getConfirmedBy(),
                po.getConfirmedAt(),
                po.getCancelledBy(),
                po.getCancelledAt(),
                po.getCreatedAt(),
                po.getUpdatedAt(),
                po.getVersion());

        return Optional.of(entity);
    }

    @Override
    public Long save(StockInboundEntity entity) {
        StockInboundPO po = converter.toPO(entity);
        if (po.getId() == null) {
            inboundMapper.insert(po);
        } else {
            inboundMapper.updateById(po);
        }

        Long inboundId = po.getId();

        // 明细采用先删后插，保证与聚合一致
        itemMapper.delete(new LambdaQueryWrapper<StockInboundItemPO>()
                .eq(StockInboundItemPO::getInboundId, inboundId));

        for (StockInboundItem item : entity.getItems()) {
            StockInboundItemPO itemPO = new StockInboundItemPO();
            itemPO.setInboundId(inboundId);
            itemPO.setProductId(item.getProductId());
            itemPO.setProductName(item.getProductName());
            itemPO.setQuantity(item.getQuantity());
            itemPO.setUnitPrice(item.getUnitPrice());
            itemPO.setAmount(item.amount());
            itemMapper.insert(itemPO);
        }
        return inboundId;
    }

    private StockInboundItem toDomainItem(StockInboundItemPO po) {
        return new StockInboundItem(po.getProductId(), po.getProductName(),
                po.getQuantity(), po.getUnitPrice());
    }
}
