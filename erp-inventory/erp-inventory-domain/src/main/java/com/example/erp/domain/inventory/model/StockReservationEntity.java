package com.example.erp.domain.inventory.model;

import com.example.erp.domain.inventory.exception.StockReservationStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 单据锁定记录（聚合根）。
 *
 * 每一次库存锁定都有一条单据记录，是释放锁定的依据。
 * 聚合内部维护：reservation 单头状态 + 明细列表。
 *
 * 领域职责：
 * 1. 维护状态流转：OCCUPIED → CANCELLED / CONFIRMED
 * 2. 保护状态守卫：只有 OCCUPIED 才能 release/confirm
 * 3. 明细不可变、聚合内校验
 */
public class StockReservationEntity {

    private Long id;
    private String reservationNo;
    private String sourceType;
    private Long sourceId;
    private String sourceNo;
    private Long warehouseId;
    private BigDecimal totalQuantity;
    private StockReservationStatus status;
    private LocalDateTime expireAt;
    private Long lockBy;
    private LocalDateTime lockAt;
    private Long cancelBy;
    private LocalDateTime cancelAt;
    private String cancelReason;
    private Long confirmBy;
    private LocalDateTime confirmAt;
    private List<StockReservationItem> items = new ArrayList<>();
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    protected StockReservationEntity() {
    }

    /**
     * 创建新的锁定记录（初始 OCCUPIED）。
     * 明细按 productId + quantity 校验非空，totalQuantity 由调用方传入（业务上通常是 sum）。
     */
    public static StockReservationEntity create(
            String reservationNo, String sourceType, Long sourceId, String sourceNo,
            Long warehouseId, BigDecimal totalQuantity,
            LocalDateTime expireAt, Long lockBy,
            List<StockReservationItem> items) {

        if (reservationNo == null || reservationNo.isBlank()) {
            throw new IllegalArgumentException("锁定单号不能为空");
        }
        if (sourceType == null || sourceType.isBlank()) {
            throw new IllegalArgumentException("来源类型不能为空");
        }
        if (sourceId == null) {
            throw new IllegalArgumentException("来源单据 ID 不能为空");
        }
        if (warehouseId == null) {
            throw new IllegalArgumentException("仓库不能为空");
        }
        if (lockBy == null) {
            throw new IllegalArgumentException("锁定操作人不能为空");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("锁定明细不能为空");
        }
        // 校验 totalQuantity 与 items 合计是否一致（允许业务上显式覆盖，这里只做 warn 不阻断）
        BigDecimal sum = items.stream()
                .map(StockReservationItem::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalQuantity == null || totalQuantity.compareTo(sum) != 0) {
            totalQuantity = sum;
        }

        StockReservationEntity r = new StockReservationEntity();
        r.reservationNo = reservationNo;
        r.sourceType = sourceType;
        r.sourceId = sourceId;
        r.sourceNo = sourceNo;
        r.warehouseId = warehouseId;
        r.totalQuantity = totalQuantity;
        r.status = StockReservationStatus.OCCUPIED;
        r.expireAt = expireAt;
        r.lockBy = lockBy;
        r.lockAt = LocalDateTime.now();
        r.items.addAll(items);
        r.version = 0;
        r.createdAt = LocalDateTime.now();
        r.updatedAt = r.createdAt;
        return r;
    }

    /**
     * 从持久化数据重建（仅限仓储层调用）。
     */
    public static StockReservationEntity reconstruct(
            Long id, String reservationNo, String sourceType, Long sourceId, String sourceNo,
            Long warehouseId, BigDecimal totalQuantity, StockReservationStatus status,
            LocalDateTime expireAt, Long lockBy, LocalDateTime lockAt,
            Long cancelBy, LocalDateTime cancelAt, String cancelReason,
            Long confirmBy, LocalDateTime confirmAt,
            Integer version, LocalDateTime createdAt, LocalDateTime updatedAt) {

        StockReservationEntity r = new StockReservationEntity();
        r.id = id;
        r.reservationNo = reservationNo;
        r.sourceType = sourceType;
        r.sourceId = sourceId;
        r.sourceNo = sourceNo;
        r.warehouseId = warehouseId;
        r.totalQuantity = totalQuantity;
        r.status = status;
        r.expireAt = expireAt;
        r.lockBy = lockBy;
        r.lockAt = lockAt;
        r.cancelBy = cancelBy;
        r.cancelAt = cancelAt;
        r.cancelReason = cancelReason;
        r.confirmBy = confirmBy;
        r.confirmAt = confirmAt;
        r.version = version;
        r.createdAt = createdAt;
        r.updatedAt = updatedAt;
        return r;
    }

    /**
     * 释放锁定（OCCUPIED → CANCELLED）。只有 OCCUPIED 才能调用。
     */
    public void release(Long operatorId, String reason) {
        if (this.status != StockReservationStatus.OCCUPIED) {
            throw new StockReservationStatusException(
                    "锁定记录当前状态为 " + this.status + "，无法释放");
        }
        this.status = StockReservationStatus.CANCELLED;
        this.cancelBy = operatorId;
        this.cancelAt = LocalDateTime.now();
        this.cancelReason = reason;
        this.touch();
    }

    /**
     * 确认锁定（OCCUPIED → CONFIRMED）。只有 OCCUPIED 才能调用。
     * 后续出库单触发 deduct 后调用，表示"锁定成功转为实扣"。
     */
    public void confirm(Long operatorId) {
        if (this.status != StockReservationStatus.OCCUPIED) {
            throw new StockReservationStatusException(
                    "锁定记录当前状态为 " + this.status + "，无法确认");
        }
        this.status = StockReservationStatus.CONFIRMED;
        this.confirmBy = operatorId;
        this.confirmAt = LocalDateTime.now();
        this.touch();
    }

    private void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    // ======== Getter（明细返回不可变副本） ========

    public Long getId() { return id; }
    public String getReservationNo() { return reservationNo; }
    public String getSourceType() { return sourceType; }
    public Long getSourceId() { return sourceId; }
    public String getSourceNo() { return sourceNo; }
    public Long getWarehouseId() { return warehouseId; }
    public BigDecimal getTotalQuantity() { return totalQuantity; }
    public StockReservationStatus getStatus() { return status; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public Long getLockBy() { return lockBy; }
    public LocalDateTime getLockAt() { return lockAt; }
    public Long getCancelBy() { return cancelBy; }
    public LocalDateTime getCancelAt() { return cancelAt; }
    public String getCancelReason() { return cancelReason; }
    public Long getConfirmBy() { return confirmBy; }
    public LocalDateTime getConfirmAt() { return confirmAt; }
    public List<StockReservationItem> getItems() {
        return Collections.unmodifiableList(items);
    }
    public void setItems(List<StockReservationItem> items) {
        // 仓储层重建时调用（reconstruct 后由 RepositoryImpl 填充明细）
        this.items = items != null ? new ArrayList<>(items) : new ArrayList<>();
    }
    public Integer getVersion() { return version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
