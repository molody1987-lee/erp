package com.example.erp.infrastructure.inventory.persistence.converter;

import com.example.erp.domain.inventory.model.StockInboundEntity;
import com.example.erp.infrastructure.inventory.persistence.po.StockInboundPO;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-12-02T13:28:11+0800",
    comments = "version: 1.6.3, compiler: Eclipse JDT (IDE) 3.46.100.v20260826-1225, environment: Java 21.0.12.1 (Eclipse Adoptium)"
)
@Component
public class StockInboundPersistenceConverterImpl implements StockInboundPersistenceConverter {

    @Override
    public StockInboundPO toPO(StockInboundEntity entity) {
        if ( entity == null ) {
            return null;
        }

        StockInboundPO stockInboundPO = new StockInboundPO();

        stockInboundPO.setCancelledAt( entity.getCancelledAt() );
        stockInboundPO.setCancelledBy( entity.getCancelledBy() );
        stockInboundPO.setConfirmedAt( entity.getConfirmedAt() );
        stockInboundPO.setConfirmedBy( entity.getConfirmedBy() );
        stockInboundPO.setCreatedAt( entity.getCreatedAt() );
        stockInboundPO.setId( entity.getId() );
        stockInboundPO.setOrderNo( entity.getOrderNo() );
        if ( entity.getStatus() != null ) {
            stockInboundPO.setStatus( entity.getStatus().name() );
        }
        stockInboundPO.setSupplierId( entity.getSupplierId() );
        stockInboundPO.setSupplierName( entity.getSupplierName() );
        stockInboundPO.setTotalAmount( entity.getTotalAmount() );
        stockInboundPO.setUpdatedAt( entity.getUpdatedAt() );
        stockInboundPO.setVersion( entity.getVersion() );
        stockInboundPO.setWarehouseId( entity.getWarehouseId() );

        return stockInboundPO;
    }
}
