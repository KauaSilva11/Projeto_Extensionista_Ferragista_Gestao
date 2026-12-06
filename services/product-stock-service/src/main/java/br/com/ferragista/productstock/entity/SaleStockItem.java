package br.com.ferragista.productstock.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Item baixado do estoque por uma venda, com o preço unitário do catálogo no momento da baixa. */
@Embeddable
public class SaleStockItem {

	@Column(name = "product_id", nullable = false, updatable = false)
	private UUID productId;

	@Column(nullable = false, updatable = false)
	private int quantity;

	@Column(name = "unit_price", nullable = false, updatable = false, precision = 12, scale = 2)
	private BigDecimal unitPrice;

	protected SaleStockItem() {
	}

	public SaleStockItem(UUID productId, int quantity, BigDecimal unitPrice) {
		this.productId = productId;
		this.quantity = quantity;
		this.unitPrice = unitPrice;
	}

	public UUID getProductId() {
		return productId;
	}

	public int getQuantity() {
		return quantity;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}
}
