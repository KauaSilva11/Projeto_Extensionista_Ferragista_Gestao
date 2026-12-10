package br.com.ferragista.financial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Resposta dos relatórios (seção 18.6). */
public record ReportResponse(LocalDate startDate, LocalDate endDate, String groupBy, List<Periodo> periodos,
		Totais totais) {

	public record Periodo(String periodo, BigDecimal entradas, BigDecimal despesasPagas, BigDecimal saldo) {
	}

	public record Totais(BigDecimal entradas, BigDecimal despesasPagas, BigDecimal saldo) {
	}
}
