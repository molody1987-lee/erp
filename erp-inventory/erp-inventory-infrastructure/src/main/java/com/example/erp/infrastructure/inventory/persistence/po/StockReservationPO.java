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
 * 单据锁定记录 PO。表名：t_stock_reservation
 */
@Data
@TableName("t_stock_reservation")
public class StockReservationPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String reservationNo;
    private String sourceType;
    private Long sourceId;
    private String sourceNo;
    private Long warehouseId;
    private BigDecimal totalQuantity;
    private String status;
    private LocalDateTime expireAt;
    private Long lockBy;
    private LocalDateTime lockAt;
    private Long cancelBy;
    private LocalDateTime cancelAt;
    private String cancelReason;
    private Long confirmBy;
    private LocalDateTime confirmAt;

    @Version
    private Integer version;

    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
