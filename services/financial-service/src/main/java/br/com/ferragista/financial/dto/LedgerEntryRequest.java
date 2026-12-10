package br.com.ferragista.financial.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * Corpo de criação e de substituição de receita manual e de despesa (seção 18). {@code data} chega como texto
 * {@code AAAA-MM-DD} para que o formato seja estrito; a existência da data no calendário é conferida no serviço.
 */
public record LedgerEntryRequest(
		@NotBlank String descricao,
		@NotNull @Positive @Digits(integer = 10, fraction = 2,
				message = "deve ter no máximo 10 dígitos inteiros e 2 casas decimais") BigDecimal valor,
		@NotNull @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "deve estar no formato AAAA-MM-DD") String data) {
}
