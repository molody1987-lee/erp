package com.example.erp.interfaces.inventory.response;

public record CreateStockTransferResponse(Long id, String transferNo) {
    public static CreateStockTransferResponse from(Long id, String transferNo) {
        return new CreateStockTransferResponse(id, transferNo);
    }
}
