package com.example.erp.domain.inventory.model;

import com.example.erp.domain.inventory.exception.InvalidStockInboundException;
import com.example.erp.domain.inventory.exception.StockInboundStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 入库单（Aggregate Root）。
 *
 * 领域职责：
 * 1. 维护聚合内部不变量（明细非空、数量/单价合法、状态流转规则）
 * 2. 通过业务行为（create/confirm/cancel）改变状态
 * 3. 保护状态流转：只有 DRAFT 可确认/取消
 *
 * 状态机：
 *   DRAFT ──confirm()──▶ CONFIRMED
 *   DRAFT ──cancel()──▶  CANCELLED
 *   CONFIRMED / CANCELLED 为终态
 */
public class StockInboundEntity {

    private Long id;
    private String orderNo;
    private Long supplierId;
    private String supplierName;
    private Long warehouseId;
    private StockInboundStatus status;
    private List<StockInboundItem> items = new ArrayList<>();
    private BigDecimal totalAmount;     // 2 位小数，创建时计算
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private Long cancelledBy;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version;

    protected StockInboundEntity() {
    }

    /**
     * 创建入库单，初始状态为草稿。
     */
    public static StockInboundEntity create(String orderNo, Long supplierId, String supplierName,
                                            Long warehouseId, List<StockInboundItem> items,
                                            Long operatorId) {
        if (orderNo == null || orderNo.isBlank()) {
            throw new InvalidStockInboundException("入库单号不能为空");
        }
        if (supplierId == null) {
            throw new InvalidStockInboundException("供应商不能为空");
        }
        if (supplierName == null || supplierName.isBlank()) {
            throw new InvalidStockInboundException("供应商名称不能为空");
        }
        if (warehouseId == null) {
            throw new InvalidStockInboundException("仓库不能为空");
        }

        StockInboundEntity inbound = new StockInboundEntity();
        inbound.orderNo = orderNo;
        inbound.supplierId = supplierId;
        inbound.supplierName = supplierName;
        inbound.warehouseId = warehouseId;
        inbound.replaceItems(items);
        inbound.totalAmount = inbound.items.stream()
                .map(StockInboundItem::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        inbound.status = StockInboundStatus.DRAFT;
        LocalDateTime now = LocalDateTime.now();
        inbound.createdAt = now;
        inbound.updatedAt = now;
        inbound.version = 0;
        return inbound;
    }

    /**
     * 从持久化数据重建聚合（仅限仓储层调用）。
     */
    public static StockInboundEntity reconstruct(Long id, String orderNo, Long supplierId, String supplierName,
                                                  Long warehouseId, StockInboundStatus status,
                                                  List<StockInboundItem> items, BigDecimal totalAmount,
                                                  Long confirmedBy, LocalDateTime confirmedAt,
                                                  Long cancelledBy, LocalDateTime cancelledAt,
                                                  LocalDateTime createdAt, LocalDateTime updatedAt,
                                                  Integer version) {
        StockInboundEntity inbound = new StockInboundEntity();
        inbound.id = id;
        inbound.orderNo = orderNo;
        inbound.supplierId = supplierId;
        inbound.supplierName = supplierName;
        inbound.warehouseId = warehouseId;
        inbound.status = status;
        inbound.items = new ArrayList<>(items);
        inbound.totalAmount = totalAmount;
        inbound.confirmedBy = confirmedBy;
        inbound.confirmedAt = confirmedAt;
        inbound.cancelledBy = cancelledBy;
        inbound.cancelledAt = cancelledAt;
        inbound.createdAt = createdAt;
        inbound.updatedAt = updatedAt;
        inbound.version = version;
        return inbound;
    }

    /**
     * 确认入库，仅草稿状态允许。
     */
    public void confirm(Long operatorId) {
        ensureDraft("只有草稿状态的入库单才能确认");
        this.status = StockInboundStatus.CONFIRMED;
        this.confirmedBy = operatorId;
        this.confirmedAt = LocalDateTime.now();
        this.touch();
    }

    /**
     * 取消入库，仅草稿状态允许。
     */
    public void cancel(Long operatorId) {
        ensureDraft("只有草稿状态的入库单才能取消");
        this.status = StockInboundStatus.CANCELLED;
        this.cancelledBy = operatorId;
        this.cancelledAt = LocalDateTime.now();
        this.touch();
    }

    private void ensureDraft(String message) {
        if (this.status != StockInboundStatus.DRAFT) {
            throw new StockInboundStatusException(message);
        }
    }

    private void replaceItems(List<StockInboundItem> items) {
        if (items == null || items.isEmpty()) {
            throw new InvalidStockInboundException("入库明细不能为空");
        }
        this.items = new ArrayList<>(items);
    }

    private void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    // ======== Getter ========

    public Long getId() {
        return id;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public Long getSupplierId() {
        return supplierId;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public Long getWarehouseId() {
        return warehouseId;
    }

    public StockInboundStatus getStatus() {
        return status;
    }

    public List<StockInboundItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Long getConfirmedBy() {
        return confirmedBy;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public Long getCancelledBy() {
        return cancelledBy;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Integer getVersion() {
        return version;
    }
}
