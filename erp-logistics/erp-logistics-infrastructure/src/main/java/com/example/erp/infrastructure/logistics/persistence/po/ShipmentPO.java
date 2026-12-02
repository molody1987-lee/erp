package com.example.erp.infrastructure.logistics.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 物流单持久化对象。
 */
@Data
@TableName("t_shipment")
public class ShipmentPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private String trackingNo;

    private String status;

    private String lastNode;

    private LocalDateTime updatedAt;

    private LocalDateTime createdAt;
}
