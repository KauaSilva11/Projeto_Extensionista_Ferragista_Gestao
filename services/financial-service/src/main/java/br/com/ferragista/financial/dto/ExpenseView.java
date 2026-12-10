package br.com.ferragista.financial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import br.com.ferragista.financial.entity.Expense;
import br.com.ferragista.financial.entity.ExpenseStatus;

/** Despesa na API pública (seção 18.4). */
public record ExpenseView(UUID expenseId, String descricao, BigDecimal valor, LocalDate data, ExpenseStatus estado,
		LocalDate dataPagamento, OffsetDateTime createdAt) {

	public static ExpenseView from(Expense expense) {
		return new ExpenseView(expense.getId(), expense.getDescription(), expense.getAmount().setScale(2),
				expense.getExpenseDate(), expense.getStatus(), expense.getPaymentDate(),
				expense.getCreatedAt().atOffset(ZoneOffset.UTC));
	}
}
