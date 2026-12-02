package com.example.erp.infrastructure.inventory.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存流水 PO。表名：t_stock_flow
 *
 * 注意：流水表没有 @Version（只 insert，不 update），
 *        也没有 updated_at（只有 created_at）。
 */
@Data
@TableName("t_stock_flow")
public class StockFlowPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String flowNo;
    private Long warehouseId;
    private Long productId;
    private String changeType;
    private String sourceType;
    private Long sourceId;
    private String sourceNo;
    private BigDecimal beforeQty;
    private BigDecimal beforeLocked;
    private BigDecimal changeQty;
    private BigDecimal changeLocked;
    private BigDecimal afterQty;
    private BigDecimal afterLocked;
    private Long operatorId;
    private String remark;

    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;
}
