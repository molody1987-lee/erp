package com.example.erp.infrastructure.inventory.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.erp.application.inventory.query.PageResult;
import com.example.erp.application.inventory.query.StockTransferItemView;
import com.example.erp.application.inventory.query.StockTransferListItemView;
import com.example.erp.application.inventory.query.StockTransferQueryRepository;
import com.example.erp.application.inventory.query.StockTransferView;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockTransferItemMapper;
import com.example.erp.infrastructure.inventory.persistence.mapper.StockTransferMapper;
import com.example.erp.infrastructure.inventory.persistence.po.StockTransferItemPO;
import com.example.erp.infrastructure.inventory.persistence.po.StockTransferPO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class StockTransferQueryRepositoryImpl implements StockTransferQueryRepository {

    private final StockTransferMapper transferMapper;
    private final StockTransferItemMapper itemMapper;

    @Override
    public Optional<StockTransferView> findById(Long id) {
        StockTransferPO po = transferMapper.selectById(id);
        if (po == null) {
            return Optional.empty();
        }

        List<StockTransferItemPO> itemPOs = itemMapper.selectList(
                new LambdaQueryWrapper<StockTransferItemPO>()
                        .eq(StockTransferItemPO::getTransferId, id));

        List<StockTransferItemView> items = itemPOs.stream()
                .map(i -> new StockTransferItemView(i.getProductId(), i.getProductName(), i.getQuantity()))
                .toList();

        StockTransferView view = new StockTransferView(
                po.getId(), po.getTransferNo(),
                po.getSourceWarehouseId(), po.getTargetWarehouseId(),
                po.getStatus(), po.getTotalQuantity(), items,
                po.getConfirmedBy(), po.getConfirmedAt(),
                po.getCancelledBy(), po.getCancelledAt(),
                po.getCreatedAt(), po.getUpdatedAt());

        return Optional.of(view);
    }

    @Override
    public PageResult<StockTransferListItemView> page(Long sourceWarehouseId, Long targetWarehouseId,
                                                      String status, LocalDateTime from, LocalDateTime to,
                                                      int page, int size) {
        LambdaQueryWrapper<StockTransferPO> wrapper = new LambdaQueryWrapper<>();
        if (sourceWarehouseId != null) {
            wrapper.eq(StockTransferPO::getSourceWarehouseId, sourceWarehouseId);
        }
        if (targetWarehouseId != null) {
            wrapper.eq(StockTransferPO::getTargetWarehouseId, targetWarehouseId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(StockTransferPO::getStatus, status);
        }
        if (from != null) {
            wrapper.ge(StockTransferPO::getCreatedAt, from);
        }
        if (to != null) {
            wrapper.le(StockTransferPO::getCreatedAt, to);
        }
        wrapper.orderByDesc(StockTransferPO::getCreatedAt)
               .orderByDesc(StockTransferPO::getId);

        IPage<StockTransferPO> poPage = transferMapper.selectPage(new Page<>(page, size), wrapper);

        IPage<StockTransferListItemView> converted = poPage.convert(po -> new StockTransferListItemView(
                po.getId(), po.getTransferNo(),
                po.getSourceWarehouseId(), po.getTargetWarehouseId(),
                po.getStatus(), po.getTotalQuantity(),
                po.getConfirmedAt(), po.getCreatedAt()));

        return new PageResult<>(
                converted.getRecords(), converted.getTotal(), converted.getCurrent(), converted.getSize());
    }
}
