package br.com.ferragista.productstock.dto;

import java.util.UUID;

import br.com.ferragista.productstock.entity.SaleStockOperation;

public record SaleCompensationResponse(UUID saleId, String estado) {

	public static SaleCompensationResponse from(SaleStockOperation operation) {
		return new SaleCompensationResponse(operation.getSaleId(), operation.getStatus().name());
	}
}
