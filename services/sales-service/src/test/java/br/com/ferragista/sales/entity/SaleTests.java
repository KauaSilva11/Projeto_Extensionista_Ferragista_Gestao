package br.com.ferragista.sales.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class SaleTests {

	private final UUID productA = UUID.randomUUID();
	private final UUID productB = UUID.randomUUID();

	private Sale newSale() {
		Map<UUID, Integer> quantities = new LinkedHashMap<>();
		quantities.put(productA, 2);
		quantities.put(productB, 1);
		return Sale.pending(UUID.randomUUID(), UUID.randomUUID(), quantities);
	}

	@Test
	void newSaleIsPendingWithoutPricesAndIsNew() {
		Sale sale = newSale();

		assertThat(sale.getStatus()).isEqualTo(SaleStatus.PENDENTE);
		assertThat(sale.isNew()).isTrue();
		assertThat(sale.getTotalAmount()).isNull();
		assertThat(sale.getItems()).hasSize(2).allSatisfy(item -> assertThat(item.getUnitPrice()).isNull());
	}

	@Test
	void recordsHistoricalPricesAndTotal() {
		Sale sale = newSale();
		sale.changeStatus(SaleStatus.PENDENTE_RECONCILIACAO, "STOCK_UNCONFIRMED");

		sale.recordStockConfirmed(Map.of(productA, new BigDecimal("10.00"), productB, new BigDecimal("5.50")),
				new BigDecimal("25.50"));

		assertThat(sale.getStatus()).isEqualTo(SaleStatus.PENDENTE);
		assertThat(sale.getStatusReason()).isNull();
		assertThat(sale.getTotalAmount()).isEqualByComparingTo("25.50");
		assertThat(sale.getItems()).filteredOn(item -> item.getProductId().equals(productB))
				.singleElement().extracting(SaleItem::getUnitPrice).isEqualTo(new BigDecimal("5.50"));
	}

	@Test
	void rejectsPricesThatDoNotMatchTheItems() {
		Sale sale = newSale();

		assertThatThrownBy(() -> sale.recordStockConfirmed(Map.of(productA, BigDecimal.TEN), BigDecimal.TEN))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> sale.recordStockConfirmed(
				Map.of(productA, BigDecimal.TEN, productB, BigDecimal.ONE, UUID.randomUUID(), BigDecimal.ONE),
				BigDecimal.TEN)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void finalStatesCannotChange() {
		for (SaleStatus finalStatus : new SaleStatus[] { SaleStatus.CONCLUIDA, SaleStatus.CANCELADA,
				SaleStatus.REJEITADA }) {
			Sale sale = newSale();
			sale.changeStatus(finalStatus, null);

			assertThat(finalStatus.isFinal()).isTrue();
			assertThatThrownBy(() -> sale.changeStatus(SaleStatus.PENDENTE_RECONCILIACAO, "X"))
					.isInstanceOf(IllegalStateException.class);
		}
	}

	@Test
	void pendingAndReconciliationAreNotFinal() {
		assertThat(SaleStatus.PENDENTE.isFinal()).isFalse();
		assertThat(SaleStatus.PENDENTE_RECONCILIACAO.isFinal()).isFalse();
	}
}
