package com.example.erp.infrastructure.inventory.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockInboundPO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StockInboundMapper extends BaseMapper<StockInboundPO> {
}
