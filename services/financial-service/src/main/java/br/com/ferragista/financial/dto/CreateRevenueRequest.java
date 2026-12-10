package br.com.ferragista.financial.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Pedido interno do Sales (seção 17.2): origem da receita e valor total, sem data. */
public record CreateRevenueRequest(
		@NotNull UUID saleId,
		@NotNull @Positive @Digits(integer = 10, fraction = 2,
				message = "deve ter no máximo 10 dígitos inteiros e 2 casas decimais") BigDecimal valorTotal) {
}
