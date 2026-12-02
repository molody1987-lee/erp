package com.example.erp.infrastructure.inventory.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 入库单主表持久化对象。
 * 表名：t_stock_inbound
 */
@Data
@TableName("t_stock_inbound")
public class StockInboundPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    /**
     * 来源采购单号（用于到货诊断按采购单反查仓库作业）。
     */
    private String sourceOrderNo;

    private Long supplierId;

    private String supplierName;

    private Long warehouseId;

    private String status;

    private BigDecimal totalAmount;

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
