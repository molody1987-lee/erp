package com.example.erp.infrastructure.inventory.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 入库单明细持久化对象。
 * 表名：t_stock_inbound_item
 */
@Data
@TableName("t_stock_inbound_item")
public class StockInboundItemPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long inboundId;

    private Long productId;

    private String productName;

    private BigDecimal quantity;

    private BigDecimal unitPrice;

    private BigDecimal amount;

    private Integer deleted;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
