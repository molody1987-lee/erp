package com.example.erp.domain.inventory.model;

import com.example.erp.domain.shared.exception.DomainException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存余额（独立聚合根）。
 *
 * 仓库 + 商品唯一决定一条余额记录。
 * 乐观锁 @Version 控制并发修改。
 *
 * 三态模型：
 *   quantity = 实库存（入库累加、出库扣减）
 *   locked   = 已锁定（销售订单确认锁定、释放回可用、锁定后实扣）
 *   available = quantity - locked（可用库存，不存表里，查询时计算）
 *
 * 业务方法语义：
 *   increase(delta)   入库累加          → quantity += delta, locked 不变
 *   decrease(delta)   直接扣减（调拨）    → quantity -= delta, locked 不变（余额不足抛异常）
 *   reserve(delta)    锁定（销售订单确认） → locked += delta（可用不足抛异常）
 *   release(delta)    释放锁定            → locked -= delta（锁定不足抛异常）
 *   deduct(delta)     锁定后实扣          → quantity -= delta, locked -= delta（锁定不足抛异常）
 */
public class StockBalanceEntity {

    private Long id;
    private Long warehouseId;
    private Long productId;
    private BigDecimal quantity;
    private BigDecimal locked;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version;

    protected StockBalanceEntity() {
    }

    /**
     * 初始化余额为 0（实库存 0、锁定 0）。
     */
    public static StockBalanceEntity createIfAbsent(Long warehouseId, Long productId) {
        if (warehouseId == null) {
            throw new IllegalArgumentException("仓库不能为空");
        }
        if (productId == null) {
            throw new IllegalArgumentException("商品不能为空");
        }
        StockBalanceEntity balance = new StockBalanceEntity();
        balance.warehouseId = warehouseId;
        balance.productId = productId;
        balance.quantity = BigDecimal.ZERO;
        balance.locked = BigDecimal.ZERO;
        LocalDateTime now = LocalDateTime.now();
        balance.createdAt = now;
        balance.updatedAt = now;
        balance.version = 0;
        return balance;
    }

    /**
     * 从持久化数据重建（仅限仓储层调用）。
     */
    public static StockBalanceEntity reconstruct(Long id, Long warehouseId, Long productId,
                                                  BigDecimal quantity, BigDecimal locked,
                                                  LocalDateTime createdAt,
                                                  LocalDateTime updatedAt, Integer version) {
        StockBalanceEntity balance = new StockBalanceEntity();
        balance.id = id;
        balance.warehouseId = warehouseId;
        balance.productId = productId;
        balance.quantity = quantity;
        balance.locked = locked != null ? locked : BigDecimal.ZERO;
        balance.createdAt = createdAt;
        balance.updatedAt = updatedAt;
        balance.version = version;
        return balance;
    }

    /**
     * 入库累加。delta 必须 > 0。
     * quantity += delta，locked 不变。
     */
    public void increase(BigDecimal delta) {
        if (delta == null || delta.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("累加值必须大于 0");
        }
        this.quantity = this.quantity.add(delta);
        this.touch();
    }

    /**
     * 直接扣减（调拨源仓、任何不走锁定的直接出库）。delta 必须 > 0。
     * quantity -= delta，locked 不变。余额不足抛异常。
     */
    public void decrease(BigDecimal delta) {
        if (delta == null || delta.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("扣减值必须大于 0");
        }
        if (this.quantity.compareTo(delta) < 0) {
            throw new InsufficientStockException("库存不足：当前实库存 " + this.quantity + "，请求 " + delta);
        }
        this.quantity = this.quantity.subtract(delta);
        this.touch();
    }

    /**
     * 锁定可用库存（销售订单确认）。delta 必须 > 0。
     * locked += delta。可用库存 = quantity - locked 必须 >= delta。
     */
    public void reserve(BigDecimal delta) {
        if (delta == null || delta.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("锁定量必须大于 0");
        }
        BigDecimal available = this.quantity.subtract(this.locked);
        if (available.compareTo(delta) < 0) {
            throw new InsufficientStockException("可用库存不足：当前 " + available + "，请求锁定 " + delta);
        }
        this.locked = this.locked.add(delta);
        this.touch();
    }

    /**
     * 释放锁定（订单取消 / 超时释放）。delta 必须 > 0。
     * locked -= delta。锁定量必须 >= delta。
     */
    public void release(BigDecimal delta) {
        if (delta == null || delta.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("释放量必须大于 0");
        }
        if (this.locked.compareTo(delta) < 0) {
            throw new InsufficientStockException("锁定量不足：当前 " + this.locked + "，请求释放 " + delta);
        }
        this.locked = this.locked.subtract(delta);
        this.touch();
    }

    /**
     * 锁定后实扣（后续出库单触发）。delta 必须 > 0。
     * quantity -= delta, locked -= delta。锁定量必须 >= delta。
     */
    public void deduct(BigDecimal delta) {
        if (delta == null || delta.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("实扣量必须大于 0");
        }
        if (this.locked.compareTo(delta) < 0) {
            throw new InsufficientStockException("锁定量不足：当前 " + this.locked + "，请求实扣 " + delta);
        }
        this.quantity = this.quantity.subtract(delta);
        this.locked = this.locked.subtract(delta);
        this.touch();
    }

    private void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    // ======== Getter ========

    public Long getId() {
        return id;
    }

    public Long getWarehouseId() {
        return warehouseId;
    }

    public Long getProductId() {
        return productId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getLocked() {
        return locked;
    }

    /**
     * 可用库存 = 实库存 - 已锁定。
     */
    public BigDecimal getAvailable() {
        return quantity.subtract(locked);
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

    /**
     * 余额不足异常（定义在类内部，避免单独文件）。
     */
    public static class InsufficientStockException extends DomainException {
        public InsufficientStockException(String message) {
            super(message);
        }
    }
}
