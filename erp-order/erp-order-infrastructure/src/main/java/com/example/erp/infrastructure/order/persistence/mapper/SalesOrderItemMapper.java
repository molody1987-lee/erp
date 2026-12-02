package com.example.erp.infrastructure.order.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.erp.infrastructure.order.persistence.po.SalesOrderItemPO;

/**
 * 销售订单明细 Mapper。不加 @Mapper 注解，由启动类 @MapperScan 统一扫描。
 */
public interface SalesOrderItemMapper extends BaseMapper<SalesOrderItemPO> {
}
