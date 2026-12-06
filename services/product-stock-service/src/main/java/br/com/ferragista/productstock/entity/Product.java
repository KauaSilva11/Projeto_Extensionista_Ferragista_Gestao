package br.com.ferragista.productstock.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "products")
public class Product {

	@Id
	@Column(nullable = false, updatable = false)
	private UUID id;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal price;

	@Column(nullable = false)
	private int quantity;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Product() {
	}

	public Product(String name, BigDecimal price, int quantity) {
		this.id = UUID.randomUUID();
		setName(name);
		setPrice(price);
		setQuantity(quantity);
	}

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		createdAt = now;
		updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		updatedAt = Instant.now();
	}

	/** Tira {@code amount} unidades do estoque; falha se não houver quantidade suficiente. */
	public void decrease(int amount) {
		if (amount <= 0) {
			throw new IllegalArgumentException("A quantidade deve ser positiva.");
		}
		if (amount > quantity) {
			throw new IllegalStateException("Estoque insuficiente.");
		}
		quantity -= amount;
	}

	public void increase(int amount) {
		if (amount <= 0) {
			throw new IllegalArgumentException("A quantidade deve ser positiva.");
		}
		quantity = Math.addExact(quantity, amount);
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	public void markDeleted() {
		if (deletedAt == null) {
			deletedAt = Instant.now();
		}
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		String trimmed = Objects.requireNonNull(name, "name").trim();
		if (trimmed.isEmpty()) {
			throw new IllegalArgumentException("O nome não pode ficar em branco.");
		}
		this.name = trimmed;
	}

	public BigDecimal getPrice() {
		return price;
	}

	public void setPrice(BigDecimal price) {
		Objects.requireNonNull(price, "price");
		if (price.signum() <= 0) {
			throw new IllegalArgumentException("O preço deve ser positivo.");
		}
		this.price = price.setScale(2, RoundingMode.UNNECESSARY);
	}

	public int getQuantity() {
		return quantity;
	}

	public void setQuantity(int quantity) {
		if (quantity < 0) {
			throw new IllegalArgumentException("A quantidade não pode ser negativa.");
		}
		this.quantity = quantity;
	}

	public Instant getDeletedAt() {
		return deletedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
