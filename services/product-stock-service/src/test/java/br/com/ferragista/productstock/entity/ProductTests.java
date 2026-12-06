package br.com.ferragista.productstock.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class ProductTests {

	@Test
	void trimsNameAndKeepsTwoDecimalPlaces() {
		Product product = new Product("  Martelo ", new BigDecimal("12.5"), 3);

		assertEquals("Martelo", product.getName());
		assertEquals(new BigDecimal("12.50"), product.getPrice());
	}

	@Test
	void rejectsInvalidValues() {
		assertThrows(IllegalArgumentException.class, () -> new Product(" ", BigDecimal.ONE, 1));
		assertThrows(IllegalArgumentException.class, () -> new Product("A", BigDecimal.ZERO, 1));
		assertThrows(IllegalArgumentException.class, () -> new Product("A", BigDecimal.ONE, -1));
	}

	@Test
	void decreaseAndIncreaseChangeQuantity() {
		Product product = new Product("Prego", BigDecimal.ONE, 5);

		product.decrease(5);
		assertEquals(0, product.getQuantity());
		product.increase(2);
		assertEquals(2, product.getQuantity());
	}

	@Test
	void decreaseBeyondStockFailsWithoutChangingQuantity() {
		Product product = new Product("Prego", BigDecimal.ONE, 2);

		assertThrows(IllegalStateException.class, () -> product.decrease(3));
		assertEquals(2, product.getQuantity());
	}

	@Test
	void markDeletedIsIdempotent() {
		Product product = new Product("Prego", BigDecimal.ONE, 2);
		assertFalse(product.isDeleted());

		product.markDeleted();
		var firstDeletion = product.getDeletedAt();
		product.markDeleted();

		assertTrue(product.isDeleted());
		assertEquals(firstDeletion, product.getDeletedAt());
	}
}
