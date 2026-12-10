package br.com.ferragista.sales.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

/** Item vendido. O preço unitário é o preço histórico devolvido pelo estoque e fica nulo até a baixa ser confirmada. */
@Entity
@Table(name = "sale_items")
public class SaleItem {

	@EmbeddedId
	private SaleItemId id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId("saleId")
	@JoinColumn(name = "sale_id")
	private Sale sale;

	@Column(nullable = false, updatable = false)
	private int quantity;

	@Column(name = "unit_price", precision = 12, scale = 2)
	private BigDecimal unitPrice;

	protected SaleItem() {
	}

	SaleItem(Sale sale, UUID productId, int quantity) {
		this.id = new SaleItemId(sale.getId(), productId);
		this.sale = sale;
		this.quantity = quantity;
	}

	void recordPrice(BigDecimal unitPrice) {
		this.unitPrice = unitPrice;
	}

	public UUID getProductId() {
		return id.getProductId();
	}

	public int getQuantity() {
		return quantity;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}
}
