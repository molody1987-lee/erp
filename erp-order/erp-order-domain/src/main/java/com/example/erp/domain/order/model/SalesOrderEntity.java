package com.example.erp.domain.order.model;

import com.example.erp.domain.order.exception.SalesOrderStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 销售订单（Aggregate Root）。
 *
 * 领域职责：
 * 1. 维护聚合内部不变量
 * 2. 通过业务行为（create/modify/submit/pay/ship/sign/cancel/delete）改变状态
 * 3. 保护状态流转规则
 *
 * 状态流转：
 *   CREATED -> PENDING_PAYMENT -> PAID -> SHIPPED -> SIGNED
 *   CREATED / PENDING_PAYMENT / PAID -> CANCELLED
 */
public class SalesOrderEntity {

    private Long id;
    private String orderNo;
    private Long customerId;
    private String customerName;
    private Long warehouseId;
    private String reservationNo;
    private SalesOrderStatus status;
    private List<SalesOrderItem> items = new ArrayList<>();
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
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version;

    protected SalesOrderEntity() {
    }

    /**
     * 创建销售订单，初始状态为创建（CREATED）。
     */
    public static SalesOrderEntity create(String orderNo, Long customerId, String customerName,
                                          Long warehouseId, List<SalesOrderItem> items) {
        if (orderNo == null || orderNo.isBlank()) {
            throw new IllegalArgumentException("销售订单号不能为空");
        }
        if (customerName == null || customerName.isBlank()) {
            throw new IllegalArgumentException("客户名称不能为空");
        }
        if (warehouseId == null) {
            throw new IllegalArgumentException("仓库不能为空");
        }

        SalesOrderEntity order = new SalesOrderEntity();
        order.orderNo = orderNo;
        order.customerId = customerId;
        order.customerName = customerName;
        order.warehouseId = warehouseId;
        order.replaceItems(items);
        order.totalAmount = order.calcTotalAmount();
        order.status = SalesOrderStatus.CREATED;
        order.createdAt = LocalDateTime.now();
        order.updatedAt = order.createdAt;
        order.version = 0;
        return order;
    }

    /**
     * 从持久化数据重建聚合（仅限仓储层调用）。
     */
    public static SalesOrderEntity reconstruct(Long id, String orderNo, Long customerId, String customerName,
                                               Long warehouseId, String reservationNo, SalesOrderStatus status,
                                               List<SalesOrderItem> items, BigDecimal totalAmount,
                                               Long submitBy, LocalDateTime submitAt,
                                               Long payBy, LocalDateTime payAt,
                                               Long shipBy, LocalDateTime shipAt,
                                               Long signBy, LocalDateTime signAt,
                                               Long cancelBy, LocalDateTime cancelAt,
                                               LocalDateTime createdAt, LocalDateTime updatedAt,
                                               Integer version) {
        SalesOrderEntity order = new SalesOrderEntity();
        order.id = id;
        order.orderNo = orderNo;
        order.customerId = customerId;
        order.customerName = customerName;
        order.warehouseId = warehouseId;
        order.reservationNo = reservationNo;
        order.status = status;
        order.items = new ArrayList<>(items);
        order.totalAmount = totalAmount;
        order.submitBy = submitBy;
        order.submitAt = submitAt;
        order.payBy = payBy;
        order.payAt = payAt;
        order.shipBy = shipBy;
        order.shipAt = shipAt;
        order.signBy = signBy;
        order.signAt = signAt;
        order.cancelBy = cancelBy;
        order.cancelAt = cancelAt;
        order.createdAt = createdAt;
        order.updatedAt = updatedAt;
        order.version = version;
        return order;
    }

    /**
     * 修改销售订单，仅创建状态允许。
     */
    public void modify(Long customerId, String customerName, Long warehouseId, List<SalesOrderItem> items) {
        ensureStatus(SalesOrderStatus.CREATED, "只有创建状态的销售订单才能修改");
        if (customerName == null || customerName.isBlank()) {
            throw new IllegalArgumentException("客户名称不能为空");
        }
        if (warehouseId == null) {
            throw new IllegalArgumentException("仓库不能为空");
        }
        this.customerId = customerId;
        this.customerName = customerName;
        this.warehouseId = warehouseId;
        this.replaceItems(items);
        this.totalAmount = this.calcTotalAmount();
        this.touch();
    }

    /**
     * 提交销售订单，仅创建状态允许：创建 -> 待支付。
     */
    public void submit(Long operatorId) {
        ensureStatus(SalesOrderStatus.CREATED, "只有创建状态的销售订单才能提交");
        this.status = SalesOrderStatus.PENDING_PAYMENT;
        this.submitBy = operatorId;
        this.submitAt = LocalDateTime.now();
        this.touch();
    }

    /**
     * 标记已支付，仅待支付状态允许：待支付 -> 已支付。
     */
    public void pay(Long operatorId) {
        ensureStatus(SalesOrderStatus.PENDING_PAYMENT, "只有待支付状态的销售订单才能标记已支付");
        this.status = SalesOrderStatus.PAID;
        this.payBy = operatorId;
        this.payAt = LocalDateTime.now();
        this.touch();
    }

    /**
     * 发货，仅已支付状态允许：已支付 -> 已发货。
     */
    public void ship(Long operatorId) {
        ensureStatus(SalesOrderStatus.PAID, "只有已支付状态的销售订单才能发货");
        this.status = SalesOrderStatus.SHIPPED;
        this.shipBy = operatorId;
        this.shipAt = LocalDateTime.now();
        this.touch();
    }

    /**
     * 签收，仅已发货状态允许：已发货 -> 已签收（终态）。
     */
    public void sign(Long operatorId) {
        ensureStatus(SalesOrderStatus.SHIPPED, "只有已发货状态的销售订单才能签收");
        this.status = SalesOrderStatus.SIGNED;
        this.signBy = operatorId;
        this.signAt = LocalDateTime.now();
        this.touch();
    }

    /**
     * 取消销售订单，创建、待支付或已支付状态允许；已发货、已签收不允许。
     */
    public void cancel(Long operatorId) {
        if (this.status == SalesOrderStatus.CANCELLED) {
            throw new SalesOrderStatusException("销售订单已取消，不能重复取消");
        }
        if (this.status == SalesOrderStatus.SHIPPED || this.status == SalesOrderStatus.SIGNED) {
            throw new SalesOrderStatusException("已发货或已签收的销售订单不能取消");
        }
        // CREATED、PENDING_PAYMENT 或 PAID 允许取消
        this.status = SalesOrderStatus.CANCELLED;
        this.cancelBy = operatorId;
        this.cancelAt = LocalDateTime.now();
        this.touch();
    }

    /**
     * 删除销售订单，仅创建状态允许。
     * 删除不改变领域状态，由仓储层执行逻辑删除。
     */
    public void delete() {
        ensureStatus(SalesOrderStatus.CREATED, "只有创建状态的销售订单才能删除");
    }

    public BigDecimal totalAmount() {
        return totalAmount;
    }

    private BigDecimal calcTotalAmount() {
        return items.stream()
                .map(SalesOrderItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void ensureStatus(SalesOrderStatus expected, String message) {
        if (this.status != expected) {
            throw new SalesOrderStatusException(message);
        }
    }

    private void replaceItems(List<SalesOrderItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("销售明细不能为空");
        }
        this.items = new ArrayList<>(items);
    }

    private void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    // ---------- Getters ----------

    public Long getId() {
        return id;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public Long getWarehouseId() {
        return warehouseId;
    }

    public SalesOrderStatus getStatus() {
        return status;
    }

    public List<SalesOrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Long getSubmitBy() {
        return submitBy;
    }

    public LocalDateTime getSubmitAt() {
        return submitAt;
    }

    public Long getPayBy() {
        return payBy;
    }

    public LocalDateTime getPayAt() {
        return payAt;
    }

    public Long getShipBy() {
        return shipBy;
    }

    public LocalDateTime getShipAt() {
        return shipAt;
    }

    public Long getSignBy() {
        return signBy;
    }

    public LocalDateTime getSignAt() {
        return signAt;
    }

    public Long getCancelBy() {
        return cancelBy;
    }

    public LocalDateTime getCancelAt() {
        return cancelAt;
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

    public String getReservationNo() {
        return reservationNo;
    }

    public void setReservationNo(String reservationNo) {
        this.reservationNo = reservationNo;
    }
}
