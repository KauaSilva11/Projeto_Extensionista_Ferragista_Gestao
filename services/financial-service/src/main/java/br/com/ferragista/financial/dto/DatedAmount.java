package br.com.ferragista.financial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Data e valor de um lançamento, usados nos totais do fluxo de caixa e dos relatórios. */
public record DatedAmount(LocalDate date, BigDecimal amount) {
}
