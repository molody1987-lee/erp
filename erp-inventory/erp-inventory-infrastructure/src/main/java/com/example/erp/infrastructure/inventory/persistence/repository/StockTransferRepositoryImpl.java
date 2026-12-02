package com.example.erp.infrastructure.inventory.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.erp.domain.inventory.model.StockTransferEntity;
import com.example.erp.domain.inventory.model.StockTransferItem;
import com.example.erp.domain.inventory.model.StockTransferStatus;
import com.example.erp.domain.inventory.repository.StockTransferRepository;
import com.example.erp.infrastructure.inventory.persistence.converter.StockTransferPersistenceConverter;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockTransferItemMapper;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockTransferMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockTransferItemPO;
import com.example.erp.infrastructure.inventory.persistence.po.StockTransferPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class StockTransferRepositoryImpl implements StockTransferRepository {

    private final StockTransferMapper transferMapper;
    private final StockTransferItemMapper itemMapper;
    private final StockTransferPersistenceConverter converter;

    @Override
    public Optional<StockTransferEntity> findById(Long id) {
        StockTransferPO po = transferMapper.selectById(id);
        if (po == null) {
            return Optional.empty();
        }

        List<StockTransferItemPO> itemPOs = itemMapper.selectList(
                new LambdaQueryWrapper<StockTransferItemPO>()
                        .eq(StockTransferItemPO::getTransferId, id));

        List<StockTransferItem> items = itemPOs.stream()
                .map(this::toDomainItem)
                .toList();

        StockTransferEntity entity = StockTransferEntity.reconstruct(
                po.getId(), po.getTransferNo(),
                po.getSourceWarehouseId(), po.getTargetWarehouseId(),
                StockTransferStatus.valueOf(po.getStatus()),
                items, po.getTotalQuantity(),
                po.getConfirmedBy(), po.getConfirmedAt(),
                po.getCancelledBy(), po.getCancelledAt(),
                po.getCreatedAt(), po.getUpdatedAt(), po.getVersion());

        return Optional.of(entity);
    }

    @Override
    public Long save(StockTransferEntity entity) {
        StockTransferPO po = converter.toPO(entity);
        if (po.getId() == null) {
            transferMapper.insert(po);
        } else {
            transferMapper.updateById(po);
        }

        Long transferId = po.getId();

        // 明细先删后插
        itemMapper.delete(new LambdaQueryWrapper<StockTransferItemPO>()
                .eq(StockTransferItemPO::getTransferId, transferId));

        for (StockTransferItem item : entity.getItems()) {
            StockTransferItemPO itemPO = new StockTransferItemPO();
            itemPO.setTransferId(transferId);
            itemPO.setProductId(item.getProductId());
            itemPO.setProductName(item.getProductName());
            itemPO.setQuantity(item.getQuantity());
            itemMapper.insert(itemPO);
        }
        return transferId;
    }

    private StockTransferItem toDomainItem(StockTransferItemPO po) {
        return new StockTransferItem(po.getProductId(), po.getProductName(), po.getQuantity());
    }
}
