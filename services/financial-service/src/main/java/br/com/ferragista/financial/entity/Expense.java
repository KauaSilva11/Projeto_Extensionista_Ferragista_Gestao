package br.com.ferragista.financial.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * Despesa (seção 18.4). Nasce {@code PENDENTE} e só vira {@code PAGA} pelo pagamento. Guarda a
 * {@code Idempotency-Key} da criação e os dados originais, que não mudam em edições.
 */
@Entity
@Table(name = "expenses")
public class Expense implements Persistable<UUID> {

	@Id
	@Column(nullable = false, updatable = false)
	private UUID id;

	@Column(nullable = false, length = 255)
	private String description;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal amount;

	@Column(name = "expense_date", nullable = false)
	private LocalDate expenseDate;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private ExpenseStatus status;

	@Column(name = "payment_date")
	private LocalDate paymentDate;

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

	protected Expense() {
	}

	public static Expense create(UUID idempotencyKey, String description, BigDecimal amount, LocalDate date) {
		Expense expense = new Expense();
		expense.id = UUID.randomUUID();
		expense.description = description;
		expense.amount = amount;
		expense.expenseDate = date;
		expense.status = ExpenseStatus.PENDENTE;
		expense.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
		expense.idempotencyKey = idempotencyKey;
		expense.originalDescription = description;
		expense.originalAmount = amount;
		expense.originalDate = date;
		return expense;
	}

	/** Substitui descrição, valor e data. Não altera o estado nem a data de pagamento. */
	public void replace(String description, BigDecimal amount, LocalDate date) {
		this.description = description;
		this.amount = amount;
		this.expenseDate = date;
	}

	public void markPaid(LocalDate paymentDate) {
		if (status == ExpenseStatus.PAGA) {
			throw new IllegalStateException("A despesa " + id + " já está paga.");
		}
		this.status = ExpenseStatus.PAGA;
		this.paymentDate = paymentDate;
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

	public LocalDate getExpenseDate() {
		return expenseDate;
	}

	public ExpenseStatus getStatus() {
		return status;
	}

	public LocalDate getPaymentDate() {
		return paymentDate;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public UUID getIdempotencyKey() {
		return idempotencyKey;
	}
}
