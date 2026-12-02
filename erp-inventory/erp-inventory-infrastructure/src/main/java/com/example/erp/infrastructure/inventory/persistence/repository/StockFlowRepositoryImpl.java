package com.example.erp.infrastructure.inventory.persistence.repository;

import com.example.erp.domain.inventory.model.StockFlowChangeType;
import com.example.erp.domain.inventory.model.StockFlowRecord;
import com.example.erp.domain.inventory.repository.StockFlowRepository;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockFlowMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockFlowPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * 库存流水仓储实现。
 * 流水是 append-only，只有 insert，没有 update/delete。
 */
@Repository
@RequiredArgsConstructor
public class StockFlowRepositoryImpl implements StockFlowRepository {

    private final StockFlowMapper flowMapper;

    @Override
    public Long save(StockFlowRecord record) {
        StockFlowPO po = toPO(record);
        flowMapper.insert(po);
        return po.getId();
    }

    private StockFlowPO toPO(StockFlowRecord record) {
        StockFlowPO po = new StockFlowPO();
        po.setFlowNo(record.getFlowNo());
        po.setWarehouseId(record.getWarehouseId());
        po.setProductId(record.getProductId());
        po.setChangeType(record.getChangeType().name());
        po.setSourceType(record.getSourceType());
        po.setSourceId(record.getSourceId());
        po.setSourceNo(record.getSourceNo());
        po.setBeforeQty(record.getBeforeQty());
        po.setBeforeLocked(record.getBeforeLocked());
        po.setChangeQty(record.getChangeQty());
        po.setChangeLocked(record.getChangeLocked());
        po.setAfterQty(record.getAfterQty());
        po.setAfterLocked(record.getAfterLocked());
        po.setOperatorId(record.getOperatorId());
        po.setRemark(record.getRemark());
        po.setCreatedAt(record.getCreatedAt());
        return po;
    }
}
