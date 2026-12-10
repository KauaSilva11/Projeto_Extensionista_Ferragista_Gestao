package br.com.ferragista.productstock.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import br.com.ferragista.productstock.entity.SaleStockItem;
import br.com.ferragista.productstock.entity.SaleStockOperation;

/** Confirmação da baixa, com os preços atuais do catálogo usados na baixa. */
public record SaleStockResponse(UUID saleId, List<Item> itens) {

	public record Item(UUID produtoId, int quantidade, BigDecimal precoUnitario) {

		static Item from(SaleStockItem item) {
			return new Item(item.getProductId(), item.getQuantity(), item.getUnitPrice());
		}
	}

	public static SaleStockResponse from(SaleStockOperation operation) {
		return new SaleStockResponse(operation.getSaleId(),
				operation.getItems().stream().map(Item::from).toList());
	}
}
