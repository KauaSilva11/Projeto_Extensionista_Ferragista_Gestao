package br.com.ferragista.sales.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import br.com.ferragista.sales.entity.SaleStatus;

/** Venda concluída: saleId, estado, itens com preço unitário e valor total. */
public record SaleResponse(UUID saleId, SaleStatus estado, List<Item> itens, BigDecimal valorTotal) {

	public record Item(UUID produtoId, int quantidade, BigDecimal precoUnitario) {
	}
}
