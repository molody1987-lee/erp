package com.example.erp.infrastructure.inventory.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockInboundItemPO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StockInboundItemMapper extends BaseMapper<StockInboundItemPO> {
}
