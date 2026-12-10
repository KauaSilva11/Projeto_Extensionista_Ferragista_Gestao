package br.com.ferragista.sales.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/** Venda registrada pelo Sales Service, identificada pelo saleId. */
@Entity
@Table(name = "sales")
public class Sale implements Persistable<UUID> {

	@Id
	@Column(nullable = false, updatable = false)
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private SaleStatus status;

	@Column(name = "status_reason", length = 40)
	private String statusReason;

	@Column(name = "total_amount", precision = 12, scale = 2)
	private BigDecimal totalAmount;

	@Column(name = "created_by", nullable = false, updatable = false)
	private UUID createdBy;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
	private List<SaleItem> items = new ArrayList<>();

	@Transient
	private boolean isNew = true;

	protected Sale() {
	}

	/** Cria a venda no estado {@code PENDENTE}, com os itens pedidos (produtoId e quantidade) e sem preços. */
	public static Sale pending(UUID id, UUID createdBy, Map<UUID, Integer> quantitiesByProduct) {
		Sale sale = new Sale();
		sale.id = id;
		sale.createdBy = createdBy;
		sale.status = SaleStatus.PENDENTE;
		sale.createdAt = Instant.now();
		sale.updatedAt = sale.createdAt;
		quantitiesByProduct.forEach((productId, quantity) -> sale.items.add(new SaleItem(sale, productId, quantity)));
		return sale;
	}

	/**
	 * Registra os preços históricos e o total depois da baixa confirmada. A venda volta a {@code PENDENTE}
	 * (inclusive após uma retentativa que saiu de {@code PENDENTE_RECONCILIACAO}).
	 */
	public void recordStockConfirmed(Map<UUID, BigDecimal> unitPrices, BigDecimal total) {
		ensureNotFinal();
		Map<UUID, BigDecimal> remaining = new LinkedHashMap<>(unitPrices);
		for (SaleItem item : items) {
			BigDecimal price = remaining.remove(item.getProductId());
			if (price == null) {
				throw new IllegalArgumentException("Preço ausente para o produto " + item.getProductId());
			}
			item.recordPrice(price);
		}
		if (!remaining.isEmpty()) {
			throw new IllegalArgumentException("Preço informado para produto fora da venda.");
		}
		this.totalAmount = total;
		this.status = SaleStatus.PENDENTE;
		this.statusReason = null;
		this.updatedAt = Instant.now();
	}

	public void changeStatus(SaleStatus newStatus, String reason) {
		ensureNotFinal();
		this.status = newStatus;
		this.statusReason = reason;
		this.updatedAt = Instant.now();
	}

	private void ensureNotFinal() {
		if (status.isFinal()) {
			throw new IllegalStateException("A venda " + id + " já está em estado final (" + status + ").");
		}
	}

	@PostLoad
	@PostPersist
	void markNotNew() {
		this.isNew = false;
	}

	@Override
	public UUID getId() {
		return id;
	}

	@Override
	public boolean isNew() {
		return isNew;
	}

	public SaleStatus getStatus() {
		return status;
	}

	public String getStatusReason() {
		return statusReason;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public UUID getCreatedBy() {
		return createdBy;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public List<SaleItem> getItems() {
		return List.copyOf(items);
	}
}
