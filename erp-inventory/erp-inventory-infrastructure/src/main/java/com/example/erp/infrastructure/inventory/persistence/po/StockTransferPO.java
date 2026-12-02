package com.example.erp.infrastructure.inventory.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_stock_transfer")
public class StockTransferPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String transferNo;

    private Long sourceWarehouseId;

    private Long targetWarehouseId;

    private String status;

    private BigDecimal totalQuantity;

    private Long confirmedBy;

    private LocalDateTime confirmedAt;

    private Long cancelledBy;

    private LocalDateTime cancelledAt;

    @Version
    private Integer version;

    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
