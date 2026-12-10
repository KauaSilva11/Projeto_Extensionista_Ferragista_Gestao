package br.com.ferragista.financial.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Receita originada por uma venda. Só é gravada pela inserção atômica do repositório e nunca é alterada. */
@Entity
@Immutable
@Table(name = "revenues")
public class Revenue {

	@Id
	@Column(name = "sale_id", nullable = false, updatable = false)
	private UUID saleId;

	@Column(name = "total_amount", nullable = false, updatable = false, precision = 12, scale = 2)
	private BigDecimal totalAmount;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected Revenue() {
	}

	public Revenue(UUID saleId, BigDecimal totalAmount, Instant createdAt) {
		this.saleId = saleId;
		this.totalAmount = totalAmount;
		this.createdAt = createdAt;
	}

	public UUID getSaleId() {
		return saleId;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
