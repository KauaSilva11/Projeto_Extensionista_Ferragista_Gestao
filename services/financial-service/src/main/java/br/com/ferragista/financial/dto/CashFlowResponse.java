package br.com.ferragista.financial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Resposta do fluxo de caixa (seção 18.5). */
public record CashFlowResponse(LocalDate startDate, LocalDate endDate, BigDecimal entradas,
		BigDecimal despesasPagas, BigDecimal saldo) {
}
