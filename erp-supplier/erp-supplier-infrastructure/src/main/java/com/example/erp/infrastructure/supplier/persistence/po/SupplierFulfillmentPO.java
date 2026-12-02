package com.example.erp.infrastructure.supplier.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 供应商履约记录持久化对象。
 */
@Data
@TableName("t_supplier_fulfillment")
public class SupplierFulfillmentPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private String supplierCode;

    private String supplierName;

    private String status;

    private LocalDateTime lastResponseAt;
}
