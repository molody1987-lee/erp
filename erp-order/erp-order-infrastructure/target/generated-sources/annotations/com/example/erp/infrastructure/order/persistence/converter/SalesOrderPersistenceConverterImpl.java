package com.example.erp.infrastructure.order.persistence.converter;

import com.example.erp.domain.order.model.SalesOrderEntity;
import com.example.erp.infrastructure.order.persistence.po.SalesOrderPO;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-12-02T13:28:21+0800",
    comments = "version: 1.6.3, compiler: Eclipse JDT (IDE) 3.46.100.v20260826-1225, environment: Java 21.0.12.1 (Eclipse Adoptium)"
)
@Component
public class SalesOrderPersistenceConverterImpl implements SalesOrderPersistenceConverter {

    @Override
    public SalesOrderPO toPO(SalesOrderEntity order) {
        if ( order == null ) {
            return null;
        }

        SalesOrderPO salesOrderPO = new SalesOrderPO();

        salesOrderPO.setCancelAt( order.getCancelAt() );
        salesOrderPO.setCancelBy( order.getCancelBy() );
        salesOrderPO.setCreatedAt( order.getCreatedAt() );
        salesOrderPO.setCustomerId( order.getCustomerId() );
        salesOrderPO.setCustomerName( order.getCustomerName() );
        salesOrderPO.setId( order.getId() );
        salesOrderPO.setOrderNo( order.getOrderNo() );
        salesOrderPO.setPayAt( order.getPayAt() );
        salesOrderPO.setPayBy( order.getPayBy() );
        salesOrderPO.setReservationNo( order.getReservationNo() );
        salesOrderPO.setShipAt( order.getShipAt() );
        salesOrderPO.setShipBy( order.getShipBy() );
        salesOrderPO.setSignAt( order.getSignAt() );
        salesOrderPO.setSignBy( order.getSignBy() );
        if ( order.getStatus() != null ) {
            salesOrderPO.setStatus( order.getStatus().name() );
        }
        salesOrderPO.setSubmitAt( order.getSubmitAt() );
        salesOrderPO.setSubmitBy( order.getSubmitBy() );
        salesOrderPO.setTotalAmount( order.getTotalAmount() );
        salesOrderPO.setUpdatedAt( order.getUpdatedAt() );
        salesOrderPO.setVersion( order.getVersion() );
        salesOrderPO.setWarehouseId( order.getWarehouseId() );

        return salesOrderPO;
    }
}
