package br.com.ferragista.sales.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import br.com.ferragista.sales.entity.Sale;
import br.com.ferragista.sales.entity.SaleItem;
import br.com.ferragista.sales.entity.SaleStatus;

/**
 * Venda consultada. {@code precoUnitario} e {@code valorTotal} são os valores históricos gravados depois da baixa
 * confirmada; ficam {@code null} enquanto ela não foi confirmada e nunca são estimados.
 */
public record SaleDetailResponse(UUID saleId, SaleStatus estado, OffsetDateTime createdAt, List<Item> itens,
		BigDecimal valorTotal) {

	public record Item(UUID produtoId, int quantidade, BigDecimal precoUnitario) {

		static Item from(SaleItem item) {
			return new Item(item.getProductId(), item.getQuantity(), item.getUnitPrice());
		}
	}

	/** Deve ser chamado dentro de uma transação de leitura, enquanto os itens estão acessíveis. */
	public static SaleDetailResponse from(Sale sale) {
		List<Item> items = sale.getItems().stream()
				.sorted(Comparator.comparing(SaleItem::getProductId))
				.map(Item::from)
				.toList();
		return new SaleDetailResponse(sale.getId(), sale.getStatus(),
				sale.getCreatedAt().atOffset(ZoneOffset.UTC), items, sale.getTotalAmount());
	}
}
