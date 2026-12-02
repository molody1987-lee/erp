package com.example.erp.infrastructure.order.persistence.po;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_sales_order")
public class SalesOrderPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long customerId;

    private String customerName;

    private Long warehouseId;

    private String reservationNo;

    private String status;

    private BigDecimal totalAmount;

    private Long submitBy;

    private LocalDateTime submitAt;

    private Long payBy;

    private LocalDateTime payAt;

    private Long shipBy;

    private LocalDateTime shipAt;

    private Long signBy;

    private LocalDateTime signAt;

    private Long cancelBy;

    private LocalDateTime cancelAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @Version
    private Integer version;

    @TableLogic
    private Integer deleted;
}
