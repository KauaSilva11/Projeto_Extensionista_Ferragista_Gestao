package br.com.ferragista.productstock.dto;

import java.time.Instant;
import java.util.UUID;

import br.com.ferragista.productstock.entity.Product;

public record StockResponse(UUID productId, String name, int quantity, Instant updatedAt) {

	public static StockResponse from(Product product) {
		return new StockResponse(product.getId(), product.getName(), product.getQuantity(), product.getUpdatedAt());
	}
}
