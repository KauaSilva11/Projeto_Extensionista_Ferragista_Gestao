package br.com.ferragista.financial.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Corpo do pagamento de despesa (seção 18.4). */
public record PaymentRequest(
		@NotNull @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "deve estar no formato AAAA-MM-DD") String dataPagamento) {
}
