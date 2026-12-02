package com.example.erp.infrastructure.order.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.erp.infrastructure.order.persistence.po.SalesOrderPO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 销售订单 Mapper。不加 @Mapper 注解，由启动类 @MapperScan 统一扫描。
 */
public interface SalesOrderMapper extends BaseMapper<SalesOrderPO> {

    /**
     * 查询指定前缀下已存在的最大订单号（包含逻辑删除数据，避免复用历史单号）。
     */
    @Select("SELECT order_no FROM t_sales_order WHERE order_no LIKE CONCAT(#{prefix}, '%') "
            + "ORDER BY order_no DESC LIMIT 1")
    String selectMaxOrderNoByPrefix(@Param("prefix") String prefix);
}
