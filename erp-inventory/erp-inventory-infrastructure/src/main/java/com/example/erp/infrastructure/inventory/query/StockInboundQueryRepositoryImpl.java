package com.example.erp.infrastructure.inventory.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.erp.application.inventory.query.PageResult;
import com.example.erp.application.inventory.query.StockInboundItemView;
import com.example.erp.application.inventory.query.StockInboundListItemView;
import com.example.erp.application.inventory.query.StockInboundQueryRepository;
import com.example.erp.application.inventory.query.StockInboundView;
import com.example.erp.application.inventory.query.WarehouseOperationView;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockInboundItemMapper;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockInboundMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockInboundItemPO;
import com.example.erp.infrastructure.inventory.persistence.po.StockInboundPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.example.erp.application.inventory.query.InventoryStatusCodes.INBOUND_CANCELLED;
import static com.example.erp.application.inventory.query.InventoryStatusCodes.INBOUND_CONFIRMED;
import static com.example.erp.application.inventory.query.InventoryStatusCodes.WAREHOUSE_INBOUND;
import static com.example.erp.application.inventory.query.InventoryStatusCodes.WAREHOUSE_PENDING_INBOUND;
import static com.example.erp.application.inventory.query.InventoryStatusCodes.WAREHOUSE_REJECTED;

/**
 * 入库单读侧仓储实现。
 * 绕过领域模型，直接用 MyBatis-Plus 查询，允许为性能做冗余。
 */
@Repository
@RequiredArgsConstructor
public class StockInboundQueryRepositoryImpl implements StockInboundQueryRepository {

    private final StockInboundMapper inboundMapper;
    private final StockInboundItemMapper itemMapper;

    @Override
    public Optional<StockInboundView> findById(Long id) {
        StockInboundPO po = inboundMapper.selectById(id);
        if (po == null) {
            return Optional.empty();
        }

        List<StockInboundItemPO> itemPOs = itemMapper.selectList(
                new LambdaQueryWrapper<StockInboundItemPO>()
                        .eq(StockInboundItemPO::getInboundId, id));

        List<StockInboundItemView> items = itemPOs.stream()
                .map(this::toItemView)
                .toList();

        StockInboundView view = new StockInboundView(
                po.getId(),
                po.getOrderNo(),
                po.getSupplierName(),
                po.getWarehouseId(),
                po.getStatus(),
                po.getTotalAmount(),
                items,
                po.getConfirmedBy(),
                po.getConfirmedAt(),
                po.getCancelledBy(),
                po.getCancelledAt(),
                po.getCreatedAt(),
                po.getUpdatedAt());

        return Optional.of(view);
    }

    @Override
    public Optional<WarehouseOperationView> findOperationBySourceOrderNo(String sourceOrderNo) {
        StockInboundPO po = inboundMapper.selectOne(
                new LambdaQueryWrapper<StockInboundPO>()
                        .eq(StockInboundPO::getSourceOrderNo, sourceOrderNo)
                        .orderByDesc(StockInboundPO::getId)
                        .last("LIMIT 1"));
        if (po == null) {
            return Optional.empty();
        }
        String status = switch (po.getStatus()) {
            case INBOUND_CONFIRMED -> WAREHOUSE_INBOUND;
            case INBOUND_CANCELLED -> WAREHOUSE_REJECTED;
            default -> WAREHOUSE_PENDING_INBOUND;
        };
        return Optional.of(new WarehouseOperationView(
                po.getSourceOrderNo(),
                po.getWarehouseId(),
                status,
                po.getUpdatedAt()));
    }

    @Override
    public PageResult<StockInboundListItemView> page(Long warehouseId, String status,
                                                     LocalDateTime from, LocalDateTime to,
                                                     int page, int size) {
        LambdaQueryWrapper<StockInboundPO> wrapper = new LambdaQueryWrapper<>();
        if (warehouseId != null) {
            wrapper.eq(StockInboundPO::getWarehouseId, warehouseId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(StockInboundPO::getStatus, status);
        }
        if (from != null) {
            wrapper.ge(StockInboundPO::getCreatedAt, from);
        }
        if (to != null) {
            wrapper.le(StockInboundPO::getCreatedAt, to);
        }
        wrapper.orderByDesc(StockInboundPO::getCreatedAt)
               .orderByDesc(StockInboundPO::getId);

        IPage<StockInboundPO> poPage = inboundMapper.selectPage(new Page<>(page, size), wrapper);

        IPage<StockInboundListItemView> converted = poPage.convert(po -> new StockInboundListItemView(
                po.getId(),
                po.getOrderNo(),
                po.getSupplierName(),
                po.getWarehouseId(),
                po.getStatus(),
                po.getTotalAmount(),
                po.getConfirmedAt(),
                po.getCreatedAt()));

        return new PageResult<>(
                converted.getRecords(), converted.getTotal(), converted.getCurrent(), converted.getSize());
    }

    private StockInboundItemView toItemView(StockInboundItemPO po) {
        BigDecimal amount = po.getAmount() != null ? po.getAmount()
                : po.getQuantity().multiply(po.getUnitPrice());
        return new StockInboundItemView(
                po.getProductId(), po.getProductName(),
                po.getQuantity(), po.getUnitPrice(), amount);
    }
}
