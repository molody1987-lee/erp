package com.example.erp.infrastructure.inventory.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.erp.domain.inventory.model.StockBalanceEntity;
import com.example.erp.domain.inventory.repository.StockBalanceRepository;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockBalanceMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockBalancePO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 库存余额仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class StockBalanceRepositoryImpl implements StockBalanceRepository {

    private final StockBalanceMapper balanceMapper;

    @Override
    public Optional<StockBalanceEntity> findByWarehouseAndProduct(Long warehouseId, Long productId) {
        StockBalancePO po = balanceMapper.selectOne(new LambdaQueryWrapper<StockBalancePO>()
                .eq(StockBalancePO::getWarehouseId, warehouseId)
                .eq(StockBalancePO::getProductId, productId));
        if (po == null) {
            return Optional.empty();
        }
        return Optional.of(toDomain(po));
    }

    @Override
    public List<StockBalanceEntity> findAllByWarehouseAndProducts(Long warehouseId, Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        List<StockBalancePO> pos = balanceMapper.selectList(new LambdaQueryWrapper<StockBalancePO>()
                .eq(StockBalancePO::getWarehouseId, warehouseId)
                .in(StockBalancePO::getProductId, productIds));
        return pos.stream().map(this::toDomain).toList();
    }

    @Override
    public Long save(StockBalanceEntity entity) {
        StockBalancePO po = toPO(entity);
        if (po.getId() == null) {
            balanceMapper.insert(po);
        } else {
            balanceMapper.updateById(po);
        }
        return po.getId();
    }

    private StockBalanceEntity toDomain(StockBalancePO po) {
        return StockBalanceEntity.reconstruct(
                po.getId(), po.getWarehouseId(), po.getProductId(),
                po.getQuantity(), po.getLocked(),
                po.getCreatedAt(), po.getUpdatedAt(), po.getVersion());
    }

    private StockBalancePO toPO(StockBalanceEntity entity) {
        StockBalancePO po = new StockBalancePO();
        po.setId(entity.getId());
        po.setWarehouseId(entity.getWarehouseId());
        po.setProductId(entity.getProductId());
        po.setQuantity(entity.getQuantity());
        po.setLocked(entity.getLocked());
        po.setVersion(entity.getVersion());
        po.setCreatedAt(entity.getCreatedAt());
        po.setUpdatedAt(entity.getUpdatedAt());
        return po;
    }
}
