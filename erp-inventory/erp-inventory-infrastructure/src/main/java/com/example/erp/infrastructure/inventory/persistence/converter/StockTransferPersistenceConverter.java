package com.example.erp.infrastructure.inventory.persistence.converter;

import com.example.erp.domain.inventory.model.StockTransferEntity;
import com.example.erp.infrastructure.inventory.persistence.po.StockTransferPO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface StockTransferPersistenceConverter {

    @Mapping(target = "deleted", ignore = true)
    StockTransferPO toPO(StockTransferEntity entity);
}
