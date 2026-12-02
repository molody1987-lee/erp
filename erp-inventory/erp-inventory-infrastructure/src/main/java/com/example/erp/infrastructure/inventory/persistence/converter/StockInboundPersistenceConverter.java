package com.example.erp.infrastructure.inventory.persistence.converter;

import com.example.erp.domain.inventory.model.StockInboundEntity;
import com.example.erp.infrastructure.inventory.persistence.po.StockInboundPO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * 入库单领域模型与持久化对象的结构性转换。
 * 明细（items）由仓储层单独组装，此处不参与映射。
 */
@Mapper(componentModel = "spring")
public interface StockInboundPersistenceConverter {

    @Mapping(target = "deleted", ignore = true)
    StockInboundPO toPO(StockInboundEntity entity);
}
