package com.example.erp.infrastructure.inventory.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockReservationPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 单据锁定记录 Mapper。
 */
@Mapper
public interface StockReservationMapper extends BaseMapper<StockReservationPO> {
}
