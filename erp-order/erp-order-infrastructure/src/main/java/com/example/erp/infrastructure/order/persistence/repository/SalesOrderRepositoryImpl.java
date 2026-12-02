package com.example.erp.infrastructure.order.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.domain.order.model.SalesOrderItem;
import com.example.erp.domain.order.model.SalesOrderStatus;
import com.example.erp.domain.order.repository.SalesOrderRepository;
import com.example.erp.infrastructure.order.persistence.converter.SalesOrderPersistenceConverter;
import com.example.erp.infrastructure.order.persistence.mapper.SalesOrderItemMapper;
import com.example.erp.infrastructure.order.persistence.mapper.SalesOrderMapper;
import com.example.erp.infrastructure.order.persistence.po.SalesOrderItemPO;
import com.example.erp.infrastructure.order.persistence.po.SalesOrderPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class SalesOrderRepositoryImpl implements SalesOrderRepository {

    private final SalesOrderMapper orderMapper;
    private final SalesOrderItemMapper itemMapper;
    private final SalesOrderPersistenceConverter converter;

    @Override
    public Optional<SalesOrderEntity> findById(Long id) {
        SalesOrderPO po = orderMapper.selectById(id);
        if (po == null) {
            return Optional.empty();
        }

        List<SalesOrderItemPO> itemPOs = itemMapper.selectList(
                new LambdaQueryWrapper<SalesOrderItemPO>()
                        .eq(SalesOrderItemPO::getOrderId, id));

        List<SalesOrderItem> items = itemPOs.stream()
                .map(this::toDomainItem)
                .toList();

        SalesOrderEntity order = SalesOrderEntity.reconstruct(
                po.getId(),
                po.getOrderNo(),
                po.getCustomerId(),
                po.getCustomerName(),
                po.getWarehouseId(),
                po.getReservationNo(),
                SalesOrderStatus.valueOf(po.getStatus()),
                items,
                po.getTotalAmount(),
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
                po.getUpdatedAt(),
                po.getVersion());

        return Optional.of(order);
    }

    @Override
    public Long save(SalesOrderEntity entity) {
        SalesOrderPO po = converter.toPO(entity);
        if (po.getId() == null) {
            orderMapper.insert(po);
        } else {
            orderMapper.updateById(po);
        }

        Long orderId = po.getId();

        // 明细采用先删后插的简化策略保证与聚合一致
        itemMapper.delete(new LambdaQueryWrapper<SalesOrderItemPO>()
                .eq(SalesOrderItemPO::getOrderId, orderId));

        for (SalesOrderItem item : entity.getItems()) {
            SalesOrderItemPO itemPO = new SalesOrderItemPO();
            itemPO.setOrderId(orderId);
            itemPO.setProductId(item.getProductId());
            itemPO.setProductName(item.getProductName());
            itemPO.setQuantity(item.getQuantity());
            itemPO.setUnitPrice(item.getUnitPrice());
            itemPO.setAmount(item.getAmount());
            itemMapper.insert(itemPO);
        }
        return orderId;
    }

    @Override
    public void delete(Long id) {
        orderMapper.deleteById(id);
        itemMapper.delete(new LambdaQueryWrapper<SalesOrderItemPO>()
                .eq(SalesOrderItemPO::getOrderId, id));
    }

    private SalesOrderItem toDomainItem(SalesOrderItemPO po) {
        return new SalesOrderItem(po.getProductId(), po.getProductName(),
                po.getQuantity(), po.getUnitPrice());
    }
}
