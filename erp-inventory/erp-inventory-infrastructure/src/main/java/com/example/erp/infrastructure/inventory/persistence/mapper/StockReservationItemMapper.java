package com.example.erp.infrastructure.inventory.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockReservationItemPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 锁定记录明细 Mapper。
 */
@Mapper
public interface StockReservationItemMapper extends BaseMapper<StockReservationItemPO> {
}
