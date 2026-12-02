package com.example.erp.domain.inventory.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存流水记录（值对象，append-only）。
 *
 * 每一次库存变动都对应一条流水，记录 before/after 快照。
 * 用于审计追溯 + 数据对账 + 问题排查。
 * 只有写入，没有业务状态流转，不走聚合根建模。
 */
public class StockFlowRecord {

    private String flowNo;
    private Long warehouseId;
    private Long productId;
    private StockFlowChangeType changeType;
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
    private LocalDateTime createdAt;

    /**
     * 构造流水记录（业务调用入口）。
     * before/after 快照由调用方从余额实体获取。
     */
    public StockFlowRecord(
            String flowNo, Long warehouseId, Long productId,
            StockFlowChangeType changeType,
            String sourceType, Long sourceId, String sourceNo,
            BigDecimal beforeQty, BigDecimal beforeLocked,
            BigDecimal changeQty, BigDecimal changeLocked,
            BigDecimal afterQty, BigDecimal afterLocked,
            Long operatorId, String remark) {

        if (flowNo == null || flowNo.isBlank()) {
            throw new IllegalArgumentException("流水号不能为空");
        }
        if (warehouseId == null) {
            throw new IllegalArgumentException("仓库不能为空");
        }
        if (productId == null) {
            throw new IllegalArgumentException("商品不能为空");
        }
        if (changeType == null) {
            throw new IllegalArgumentException("变更类型不能为空");
        }
        if (operatorId == null) {
            throw new IllegalArgumentException("操作人不能为空");
        }
        this.flowNo = flowNo;
        this.warehouseId = warehouseId;
        this.productId = productId;
        this.changeType = changeType;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
        this.sourceNo = sourceNo;
        this.beforeQty = beforeQty;
        this.beforeLocked = beforeLocked;
        this.changeQty = changeQty;
        this.changeLocked = changeLocked;
        this.afterQty = afterQty;
        this.afterLocked = afterLocked;
        this.operatorId = operatorId;
        this.remark = remark;
        this.createdAt = LocalDateTime.now();
    }

    /**
     * 从持久化重建（RepositoryImpl 用）。
     */
    public static StockFlowRecord reconstruct(
            String flowNo, Long warehouseId, Long productId,
            StockFlowChangeType changeType,
            String sourceType, Long sourceId, String sourceNo,
            BigDecimal beforeQty, BigDecimal beforeLocked,
            BigDecimal changeQty, BigDecimal changeLocked,
            BigDecimal afterQty, BigDecimal afterLocked,
            Long operatorId, String remark, LocalDateTime createdAt) {

        StockFlowRecord r = new StockFlowRecord(flowNo, warehouseId, productId, changeType,
                sourceType, sourceId, sourceNo,
                beforeQty, beforeLocked, changeQty, changeLocked,
                afterQty, afterLocked, operatorId, remark);
        r.createdAt = createdAt;
        return r;
    }

    // ======== Getter（流水只读） ========

    public String getFlowNo() { return flowNo; }
    public Long getWarehouseId() { return warehouseId; }
    public Long getProductId() { return productId; }
    public StockFlowChangeType getChangeType() { return changeType; }
    public String getSourceType() { return sourceType; }
    public Long getSourceId() { return sourceId; }
    public String getSourceNo() { return sourceNo; }
    public BigDecimal getBeforeQty() { return beforeQty; }
    public BigDecimal getBeforeLocked() { return beforeLocked; }
    public BigDecimal getChangeQty() { return changeQty; }
    public BigDecimal getChangeLocked() { return changeLocked; }
    public BigDecimal getAfterQty() { return afterQty; }
    public BigDecimal getAfterLocked() { return afterLocked; }
    public Long getOperatorId() { return operatorId; }
    public String getRemark() { return remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
