package br.com.ferragista.financial.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * Receita manual (seção 18.3). Guarda a {@code Idempotency-Key} da criação e os dados originais, que não mudam
 * em edições, para reconhecer reenvios da mesma chave.
 */
@Entity
@Table(name = "manual_revenues")
public class ManualRevenue implements Persistable<UUID> {

	@Id
	@Column(nullable = false, updatable = false)
	private UUID id;

	@Column(nullable = false, length = 255)
	private String description;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal amount;

	@Column(name = "revenue_date", nullable = false)
	private LocalDate revenueDate;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "idempotency_key", nullable = false, updatable = false)
	private UUID idempotencyKey;

	@Column(name = "original_description", nullable = false, updatable = false, length = 255)
	private String originalDescription;

	@Column(name = "original_amount", nullable = false, updatable = false, precision = 12, scale = 2)
	private BigDecimal originalAmount;

	@Column(name = "original_date", nullable = false, updatable = false)
	private LocalDate originalDate;

	@Transient
	private boolean isNew = true;

	protected ManualRevenue() {
	}

	public static ManualRevenue create(UUID idempotencyKey, String description, BigDecimal amount, LocalDate date) {
		ManualRevenue revenue = new ManualRevenue();
		revenue.id = UUID.randomUUID();
		revenue.description = description;
		revenue.amount = amount;
		revenue.revenueDate = date;
		// O banco guarda microssegundos; truncar aqui mantém a resposta de criação igual às consultas.
		revenue.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
		revenue.idempotencyKey = idempotencyKey;
		revenue.originalDescription = description;
		revenue.originalAmount = amount;
		revenue.originalDate = date;
		return revenue;
	}

	public void replace(String description, BigDecimal amount, LocalDate date) {
		this.description = description;
		this.amount = amount;
		this.revenueDate = date;
	}

	/** Compara com os dados da criação, não com os dados atuais (que podem ter sido editados). */
	public boolean matchesOriginal(String description, BigDecimal amount, LocalDate date) {
		return originalDescription.equals(description) && originalAmount.compareTo(amount) == 0
				&& originalDate.equals(date);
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

	public String getDescription() {
		return description;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public LocalDate getRevenueDate() {
		return revenueDate;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public UUID getIdempotencyKey() {
		return idempotencyKey;
	}
}
