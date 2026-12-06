package br.com.ferragista.productstock.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

/** Registro da baixa de estoque de uma venda, identificado pelo saleId. */
@Entity
@Table(name = "sale_stock_operations")
public class SaleStockOperation {

	@Id
	@Column(name = "sale_id", nullable = false, updatable = false)
	private UUID saleId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private SaleStockStatus status;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "compensated_at")
	private Instant compensatedAt;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "sale_stock_items", joinColumns = @JoinColumn(name = "sale_id"))
	private List<SaleStockItem> items = new ArrayList<>();

	protected SaleStockOperation() {
	}

	public SaleStockOperation(UUID saleId, List<SaleStockItem> items) {
		this.saleId = saleId;
		this.status = SaleStockStatus.BAIXADO;
		this.createdAt = Instant.now();
		this.items = new ArrayList<>(items);
	}

	public void markCompensated() {
		if (status == SaleStockStatus.COMPENSADO) {
			throw new IllegalStateException("A baixa já foi compensada.");
		}
		status = SaleStockStatus.COMPENSADO;
		compensatedAt = Instant.now();
	}

	public UUID getSaleId() {
		return saleId;
	}

	public SaleStockStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getCompensatedAt() {
		return compensatedAt;
	}

	public List<SaleStockItem> getItems() {
		return List.copyOf(items);
	}
}
