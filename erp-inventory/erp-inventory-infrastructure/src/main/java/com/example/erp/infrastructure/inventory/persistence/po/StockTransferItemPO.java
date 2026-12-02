package com.example.erp.infrastructure.inventory.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_stock_transfer_item")
public class StockTransferItemPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long transferId;

    private Long productId;

    private String productName;

    private BigDecimal quantity;

    private Integer deleted;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
