package com.example.erp.infrastructure.inventory.persistence.converter;

import com.example.erp.domain.inventory.model.StockTransferEntity;
import com.example.erp.infrastructure.inventory.persistence.po.StockTransferPO;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-12-02T13:28:12+0800",
    comments = "version: 1.6.3, compiler: Eclipse JDT (IDE) 3.46.100.v20260826-1225, environment: Java 21.0.12.1 (Eclipse Adoptium)"
)
@Component
public class StockTransferPersistenceConverterImpl implements StockTransferPersistenceConverter {

    @Override
    public StockTransferPO toPO(StockTransferEntity entity) {
        if ( entity == null ) {
            return null;
        }

        StockTransferPO stockTransferPO = new StockTransferPO();

        stockTransferPO.setCancelledAt( entity.getCancelledAt() );
        stockTransferPO.setCancelledBy( entity.getCancelledBy() );
        stockTransferPO.setConfirmedAt( entity.getConfirmedAt() );
        stockTransferPO.setConfirmedBy( entity.getConfirmedBy() );
        stockTransferPO.setCreatedAt( entity.getCreatedAt() );
        stockTransferPO.setId( entity.getId() );
        stockTransferPO.setSourceWarehouseId( entity.getSourceWarehouseId() );
        if ( entity.getStatus() != null ) {
            stockTransferPO.setStatus( entity.getStatus().name() );
        }
        stockTransferPO.setTargetWarehouseId( entity.getTargetWarehouseId() );
        stockTransferPO.setTotalQuantity( entity.getTotalQuantity() );
        stockTransferPO.setTransferNo( entity.getTransferNo() );
        stockTransferPO.setUpdatedAt( entity.getUpdatedAt() );
        stockTransferPO.setVersion( entity.getVersion() );

        return stockTransferPO;
    }
}
