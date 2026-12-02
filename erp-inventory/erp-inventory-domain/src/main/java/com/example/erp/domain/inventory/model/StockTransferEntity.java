package com.example.erp.domain.inventory.model;

import com.example.erp.domain.inventory.exception.InvalidStockTransferException;
import com.example.erp.domain.inventory.exception.StockTransferStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 调拨单（Aggregate Root）。
 *
 * 领域职责：
 * 1. 维护聚合内部不变量（源仓 != 目标仓、明细非空、数量 > 0、状态流转规则）
 * 2. 通过业务行为（create/confirm/cancel）改变状态
 * 3. 保护状态流转：只有 DRAFT 可确认/取消
 *
 * 注意：源仓扣减与目标仓增加是两个独立的 StockBalanceEntity 聚合，
 *       由 ConfirmStockTransferHandler 编排，不在本聚合内直接操作余额。
 */
public class StockTransferEntity {

    private Long id;
    private String transferNo;
    private Long sourceWarehouseId;
    private Long targetWarehouseId;
    private StockTransferStatus status;
    private List<StockTransferItem> items = new ArrayList<>();
    private BigDecimal totalQuantity;   // 明细数量汇总
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private Long cancelledBy;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version;

    protected StockTransferEntity() {
    }

    public static StockTransferEntity create(String transferNo, Long sourceWarehouseId, Long targetWarehouseId,
                                             List<StockTransferItem> items, Long operatorId) {
        if (transferNo == null || transferNo.isBlank()) {
            throw new InvalidStockTransferException("调拨单号不能为空");
        }
        if (sourceWarehouseId == null || targetWarehouseId == null) {
            throw new InvalidStockTransferException("源仓与目标仓都不能为空");
        }
        if (sourceWarehouseId.equals(targetWarehouseId)) {
            throw new InvalidStockTransferException("源仓与目标仓不能相同");
        }

        StockTransferEntity transfer = new StockTransferEntity();
        transfer.transferNo = transferNo;
        transfer.sourceWarehouseId = sourceWarehouseId;
        transfer.targetWarehouseId = targetWarehouseId;
        transfer.replaceItems(items);
        transfer.totalQuantity = transfer.items.stream()
                .map(StockTransferItem::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        transfer.status = StockTransferStatus.DRAFT;
        LocalDateTime now = LocalDateTime.now();
        transfer.createdAt = now;
        transfer.updatedAt = now;
        transfer.version = 0;
        return transfer;
    }

    public static StockTransferEntity reconstruct(Long id, String transferNo,
                                                  Long sourceWarehouseId, Long targetWarehouseId,
                                                  StockTransferStatus status,
                                                  List<StockTransferItem> items, BigDecimal totalQuantity,
                                                  Long confirmedBy, LocalDateTime confirmedAt,
                                                  Long cancelledBy, LocalDateTime cancelledAt,
                                                  LocalDateTime createdAt, LocalDateTime updatedAt,
                                                  Integer version) {
        StockTransferEntity transfer = new StockTransferEntity();
        transfer.id = id;
        transfer.transferNo = transferNo;
        transfer.sourceWarehouseId = sourceWarehouseId;
        transfer.targetWarehouseId = targetWarehouseId;
        transfer.status = status;
        transfer.items = new ArrayList<>(items);
        transfer.totalQuantity = totalQuantity;
        transfer.confirmedBy = confirmedBy;
        transfer.confirmedAt = confirmedAt;
        transfer.cancelledBy = cancelledBy;
        transfer.cancelledAt = cancelledAt;
        transfer.createdAt = createdAt;
        transfer.updatedAt = updatedAt;
        transfer.version = version;
        return transfer;
    }

    public void confirm(Long operatorId) {
        ensureDraft("只有草稿状态的调拨单才能确认");
        this.status = StockTransferStatus.CONFIRMED;
        this.confirmedBy = operatorId;
        this.confirmedAt = LocalDateTime.now();
        this.touch();
    }

    public void cancel(Long operatorId) {
        ensureDraft("只有草稿状态的调拨单才能取消");
        this.status = StockTransferStatus.CANCELLED;
        this.cancelledBy = operatorId;
        this.cancelledAt = LocalDateTime.now();
        this.touch();
    }

    private void ensureDraft(String message) {
        if (this.status != StockTransferStatus.DRAFT) {
            throw new StockTransferStatusException(message);
        }
    }

    private void replaceItems(List<StockTransferItem> items) {
        if (items == null || items.isEmpty()) {
            throw new InvalidStockTransferException("调拨明细不能为空");
        }
        this.items = new ArrayList<>(items);
    }

    private void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    // ======== Getter ========

    public Long getId() { return id; }
    public String getTransferNo() { return transferNo; }
    public Long getSourceWarehouseId() { return sourceWarehouseId; }
    public Long getTargetWarehouseId() { return targetWarehouseId; }
    public StockTransferStatus getStatus() { return status; }
    public List<StockTransferItem> getItems() { return Collections.unmodifiableList(items); }
    public BigDecimal getTotalQuantity() { return totalQuantity; }
    public Long getConfirmedBy() { return confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public Long getCancelledBy() { return cancelledBy; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public Integer getVersion() { return version; }
}
