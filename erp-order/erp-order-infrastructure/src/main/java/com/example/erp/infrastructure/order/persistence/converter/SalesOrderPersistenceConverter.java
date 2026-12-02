package com.example.erp.infrastructure.order.persistence.converter;

import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.infrastructure.order.persistence.po.SalesOrderPO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * 销售订单领域模型与持久化对象的结构性转换。
 * 明细（items）由仓储层单独组装，此处不参与映射。
 */
@Mapper(componentModel = "spring")
public interface SalesOrderPersistenceConverter {

    @Mapping(target = "deleted", ignore = true)
    SalesOrderPO toPO(SalesOrderEntity order);
}
