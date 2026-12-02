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
 * 锁定记录明细 PO。表名：t_stock_reservation_item
 */
@Data
@TableName("t_stock_reservation_item")
public class StockReservationItemPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reservationId;
    private Long productId;
    private String productName;
    private BigDecimal quantity;

    @Version
    private Integer version;

    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
