package br.com.ferragista.productstock.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** Pedido interno de Sales: saleId e lista completa de itens (produtoId e quantidade, sem preço). */
public record SaleStockRequest(
		@NotNull UUID saleId,
		@NotEmpty List<@NotNull @Valid Item> itens) {

	public record Item(@NotNull UUID produtoId, @NotNull @Min(1) Integer quantidade) {
	}
}
