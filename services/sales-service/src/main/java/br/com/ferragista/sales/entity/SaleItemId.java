package br.com.ferragista.sales.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class SaleItemId implements Serializable {

	private static final long serialVersionUID = 1L;

	@Column(name = "sale_id", nullable = false, updatable = false)
	private UUID saleId;

	@Column(name = "product_id", nullable = false, updatable = false)
	private UUID productId;

	protected SaleItemId() {
	}

	public SaleItemId(UUID saleId, UUID productId) {
		this.saleId = saleId;
		this.productId = productId;
	}

	public UUID getSaleId() {
		return saleId;
	}

	public UUID getProductId() {
		return productId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof SaleItemId that)) {
			return false;
		}
		return Objects.equals(saleId, that.saleId) && Objects.equals(productId, that.productId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(saleId, productId);
	}
}
