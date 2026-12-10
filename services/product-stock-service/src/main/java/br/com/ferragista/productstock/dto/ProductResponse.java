package br.com.ferragista.productstock.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import br.com.ferragista.productstock.entity.Product;

public record ProductResponse(
		UUID id,
		String name,
		BigDecimal price,
		int quantity,
		Instant createdAt,
		Instant updatedAt) {

	public static ProductResponse from(Product product) {
		return new ProductResponse(product.getId(), product.getName(), product.getPrice(), product.getQuantity(),
				product.getCreatedAt(), product.getUpdatedAt());
	}
}
