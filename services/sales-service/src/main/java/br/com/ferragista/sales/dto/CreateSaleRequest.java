package br.com.ferragista.sales.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Pedido de venda: somente produtoId e quantidade. O cliente não informa preço.
 *
 * <p>{@code quantidade} é lida como {@link BigDecimal} para que valores fracionários (por exemplo 1.5) sejam
 * rejeitados de forma explícita em vez de arredondados pelo desserializador.
 */
public record CreateSaleRequest(
		@NotEmpty List<@NotNull @Valid Item> itens) {

	public record Item(
			@NotNull UUID produtoId,
			@NotNull @DecimalMin(value = "1", message = "deve ser um inteiro maior ou igual a 1")
			@Digits(integer = 9, fraction = 0, message = "deve ser um inteiro maior ou igual a 1") BigDecimal quantidade) {
	}
}
