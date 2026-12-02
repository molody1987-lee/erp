package com.example.erp.infrastructure.order.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.erp.application.order.query.PageResult;
import com.example.erp.application.order.query.SalesOrderItemView;
import com.example.erp.application.order.query.SalesOrderListItemView;
import com.example.erp.application.order.query.SalesOrderQueryRepository;
import com.example.erp.application.order.query.SalesOrderView;
import com.example.erp.infrastructure.order.persistence.mapper.SalesOrderItemMapper;
import com.example.erp.infrastructure.order.persistence.mapper.SalesOrderMapper;
import com.example.erp.infrastructure.order.persistence.po.SalesOrderItemPO;
import com.example.erp.infrastructure.order.persistence.po.SalesOrderPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class SalesOrderQueryRepositoryImpl implements SalesOrderQueryRepository {

    private final SalesOrderMapper orderMapper;
    private final SalesOrderItemMapper itemMapper;

    @Override
    public Optional<SalesOrderView> findById(Long id) {
        SalesOrderPO po = orderMapper.selectById(id);
        if (po == null) {
            return Optional.empty();
        }

        List<SalesOrderItemPO> itemPOs = itemMapper.selectList(
                new LambdaQueryWrapper<SalesOrderItemPO>()
                        .eq(SalesOrderItemPO::getOrderId, id));

        List<SalesOrderItemView> items = itemPOs.stream()
                .map(this::toItemView)
                .toList();

        SalesOrderView view = new SalesOrderView(
                po.getId(),
                po.getOrderNo(),
                po.getCustomerName(),
                po.getWarehouseId(),
                po.getStatus(),
                po.getTotalAmount(),
                items,
                po.getSubmitBy(),
                po.getSubmitAt(),
                po.getPayBy(),
                po.getPayAt(),
                po.getShipBy(),
                po.getShipAt(),
                po.getSignBy(),
                po.getSignAt(),
                po.getCancelBy(),
                po.getCancelAt(),
                po.getCreatedAt(),
                po.getUpdatedAt());

        return Optional.of(view);
    }

    @Override
    public PageResult<SalesOrderListItemView> page(String status, String customerName,
                                                   java.time.LocalDateTime from, java.time.LocalDateTime to,
                                                   int page, int size) {
        LambdaQueryWrapper<SalesOrderPO> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(status)) {
            wrapper.eq(SalesOrderPO::getStatus, status);
        }
        if (StringUtils.hasText(customerName)) {
            wrapper.like(SalesOrderPO::getCustomerName, customerName);
        }
        if (from != null) {
            wrapper.ge(SalesOrderPO::getCreatedAt, from);
        }
        if (to != null) {
            wrapper.le(SalesOrderPO::getCreatedAt, to);
        }
        wrapper.orderByDesc(SalesOrderPO::getCreatedAt);

        Page<SalesOrderPO> result = orderMapper.selectPage(new Page<>(page, size), wrapper);

        List<SalesOrderListItemView> records = result.getRecords().stream()
                .map(this::toListItemView)
                .toList();

        return new PageResult<>(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    private SalesOrderItemView toItemView(SalesOrderItemPO po) {
        return new SalesOrderItemView(
                po.getProductId(),
                po.getProductName(),
                po.getQuantity(),
                po.getUnitPrice(),
                po.getAmount());
    }

    private SalesOrderListItemView toListItemView(SalesOrderPO po) {
        return new SalesOrderListItemView(
                po.getId(),
                po.getOrderNo(),
                po.getCustomerName(),
                po.getWarehouseId(),
                po.getStatus(),
                po.getTotalAmount(),
                po.getCreatedAt(),
                po.getUpdatedAt());
    }
}
