package br.com.ferragista.financial.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import br.com.ferragista.financial.InMemoryLedger;
import br.com.ferragista.financial.dto.CashFlowResponse;
import br.com.ferragista.financial.dto.LedgerEntryRequest;
import br.com.ferragista.financial.dto.PaymentRequest;
import br.com.ferragista.financial.dto.ReportResponse;
import br.com.ferragista.financial.exception.ApiException;

class FinancialReportServiceTests {

	private final InMemoryLedger ledger = new InMemoryLedger();
	private final RevenueCatalogService revenues = new RevenueCatalogService(ledger.manualRepository,
			ledger.saleRepository);
	private final ExpenseService expenses = new ExpenseService(ledger.expenseRepository);
	private final FinancialReportService reports = new FinancialReportService(ledger.manualRepository,
			ledger.saleRepository, ledger.expenseRepository);

	private static LedgerEntryRequest request(String valor, String data) {
		return new LedgerEntryRequest("lançamento", new BigDecimal(valor), data);
	}

	private void revenue(String valor, String data) {
		revenues.create(UUID.randomUUID(), request(valor, data));
	}

	private UUID expense(String valor, String data) {
		return expenses.create(UUID.randomUUID(), request(valor, data)).body().expenseId();
	}

	private void paidExpense(String valor, String data, String paymentDate) {
		expenses.pay(expense(valor, data), new PaymentRequest(paymentDate));
	}

	private void assertApi(Throwable thrown, String code) {
		assertThat(thrown).isInstanceOfSatisfying(ApiException.class, ex -> {
			assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
			assertThat(ex.getCode()).isEqualTo(code);
		});
	}

	@Test
	void cashFlowSumsRevenuesByRevenueDateAndOnlyPaidExpensesByPaymentDate() {
		revenue("1000.00", "2026-12-10");
		revenue("500.00", "2026-12-20");
		ledger.addSaleRevenue(UUID.randomUUID(), "60.00", Instant.parse("2026-12-15T15:00:00Z"));
		// Despesa paga: conta pela data de pagamento (12-12), não pela data da despesa (11-01).
		paidExpense("320.50", "2026-11-01", "2026-12-12");
		// Despesa pendente nunca entra, mesmo com data dentro do período.
		expense("999.00", "2026-12-11");
		// Despesa paga fora do período pela data de pagamento, mesmo com a data da despesa dentro.
		paidExpense("111.00", "2026-12-05", "2027-01-05");

		CashFlowResponse flow = reports.cashFlow("2026-12-01", "2026-12-31");

		assertThat(flow.startDate()).hasToString("2026-12-01");
		assertThat(flow.endDate()).hasToString("2026-12-31");
		assertThat(flow.entradas()).isEqualTo(new BigDecimal("1560.00"));
		assertThat(flow.despesasPagas()).isEqualTo(new BigDecimal("320.50"));
		assertThat(flow.saldo()).isEqualTo(new BigDecimal("1239.50"));
	}

	@Test
	void periodIsInclusiveOnBothEnds() {
		revenue("10.00", "2026-12-01");
		revenue("20.00", "2026-12-31");
		revenue("40.00", "2026-11-30");
		revenue("80.00", "2027-01-01");
		paidExpense("1.00", "2026-12-01", "2026-12-01");
		paidExpense("2.00", "2026-12-01", "2026-12-31");
		paidExpense("4.00", "2026-12-01", "2026-11-30");
		paidExpense("8.00", "2026-12-01", "2027-01-01");

		CashFlowResponse flow = reports.cashFlow("2026-12-01", "2026-12-31");

		assertThat(flow.entradas()).isEqualTo(new BigDecimal("30.00"));
		assertThat(flow.despesasPagas()).isEqualTo(new BigDecimal("3.00"));
		assertThat(flow.saldo()).isEqualTo(new BigDecimal("27.00"));
	}

	@Test
	void saleRevenueDateUsesSaoPauloTimeAtThePeriodBoundaries() {
		// 2026-12-01T02:30Z = 2026-11-30 23:30 em São Paulo: fica fora de um período que começa em 12-01.
		ledger.addSaleRevenue(UUID.randomUUID(), "100.00", Instant.parse("2026-12-01T02:30:00Z"));
		// 2026-12-01T03:00Z = 2026-12-01 00:00 em São Paulo: primeiro instante do dia 12-01.
		ledger.addSaleRevenue(UUID.randomUUID(), "200.00", Instant.parse("2026-12-01T03:00:00Z"));
		// 2027-01-01T02:59:59Z = 2026-12-31 23:59:59 em São Paulo: ainda dentro de 12-31.
		ledger.addSaleRevenue(UUID.randomUUID(), "400.00", Instant.parse("2027-01-01T02:59:59Z"));
		// 2027-01-01T03:00Z = 2027-01-01 00:00 em São Paulo: fora.
		ledger.addSaleRevenue(UUID.randomUUID(), "800.00", Instant.parse("2027-01-01T03:00:00Z"));

		assertThat(reports.cashFlow("2026-12-01", "2026-12-31").entradas()).isEqualTo(new BigDecimal("600.00"));
		assertThat(reports.cashFlow("2026-11-30", "2026-11-30").entradas()).isEqualTo(new BigDecimal("100.00"));
		assertThat(reports.cashFlow("2027-01-01", "2027-01-01").entradas()).isEqualTo(new BigDecimal("800.00"));
	}

	@Test
	void balanceCanBeNegativeAndEmptyPeriodReturnsZeros() {
		revenue("10.00", "2026-12-10");
		paidExpense("25.50", "2026-12-10", "2026-12-10");

		CashFlowResponse negative = reports.cashFlow("2026-12-01", "2026-12-31");
		CashFlowResponse empty = reports.cashFlow("2025-01-01", "2025-01-31");

		assertThat(negative.saldo()).isEqualTo(new BigDecimal("-15.50"));
		assertThat(empty.entradas()).isEqualTo(new BigDecimal("0.00"));
		assertThat(empty.despesasPagas()).isEqualTo(new BigDecimal("0.00"));
		assertThat(empty.saldo()).isEqualTo(new BigDecimal("0.00"));
	}

	@Test
	void resultsReflectTheCurrentStateIncludingRetroactiveChanges() {
		UUID paid = expense("100.00", "2026-12-01");
		expenses.pay(paid, new PaymentRequest("2026-12-05"));
		revenue("500.00", "2026-12-05");
		assertThat(reports.cashFlow("2026-12-01", "2026-12-31").saldo()).isEqualTo(new BigDecimal("400.00"));

		// Editar o valor de uma despesa já paga altera o resultado do período passado.
		expenses.replace(paid, request("150.00", "2026-12-01"));
		assertThat(reports.cashFlow("2026-12-01", "2026-12-31").saldo()).isEqualTo(new BigDecimal("350.00"));

		// Remover a despesa paga também.
		expenses.delete(paid);
		assertThat(reports.cashFlow("2026-12-01", "2026-12-31").saldo()).isEqualTo(new BigDecimal("500.00"));
	}

	@Test
	void periodValidation() {
		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> reports.cashFlow("2026-12-31", "2026-12-01")),
				"VALIDATION_ERROR");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> reports.cashFlow("2026-02-30", "2026-12-01")),
				"VALIDATION_ERROR");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> reports.cashFlow("2026-12-01", "abc")),
				"VALIDATION_ERROR");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> reports.cashFlow(null, "2026-12-01")),
				"VALIDATION_ERROR");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(
				() -> reports.report("2026-12-31", "2026-12-01", "DAY")), "VALIDATION_ERROR");
		assertThat(reports.cashFlow("2026-12-01", "2026-12-01").entradas()).isEqualTo(new BigDecimal("0.00"));
	}

	@Test
	void reportGroupsByMonthWithPartialMonthsOnlyWithMovementAndTotalsEqualToCashFlow() {
		revenue("300.00", "2026-11-10");
		revenue("400.00", "2026-11-20");
		revenue("50.00", "2026-11-05");
		revenue("800.00", "2026-12-02");
		revenue("999.00", "2027-01-02");
		paidExpense("100.00", "2026-11-01", "2026-11-25");
		paidExpense("220.50", "2026-10-01", "2026-12-15");
		expense("777.00", "2026-12-03");

		ReportResponse report = reports.report("2026-11-15", "2026-12-31", "MONTH");

		assertThat(report.groupBy()).isEqualTo("MONTH");
		assertThat(report.periodos()).hasSize(2);
		assertThat(report.periodos().get(0).periodo()).isEqualTo("2026-11");
		assertThat(report.periodos().get(0).entradas()).isEqualTo(new BigDecimal("400.00"));
		assertThat(report.periodos().get(0).despesasPagas()).isEqualTo(new BigDecimal("100.00"));
		assertThat(report.periodos().get(0).saldo()).isEqualTo(new BigDecimal("300.00"));
		assertThat(report.periodos().get(1).periodo()).isEqualTo("2026-12");
		assertThat(report.periodos().get(1).entradas()).isEqualTo(new BigDecimal("800.00"));
		assertThat(report.periodos().get(1).despesasPagas()).isEqualTo(new BigDecimal("220.50"));
		assertThat(report.periodos().get(1).saldo()).isEqualTo(new BigDecimal("579.50"));
		CashFlowResponse flow = reports.cashFlow("2026-11-15", "2026-12-31");
		assertThat(report.totais().entradas()).isEqualTo(flow.entradas()).isEqualTo(new BigDecimal("1200.00"));
		assertThat(report.totais().despesasPagas()).isEqualTo(flow.despesasPagas())
				.isEqualTo(new BigDecimal("320.50"));
		assertThat(report.totais().saldo()).isEqualTo(flow.saldo()).isEqualTo(new BigDecimal("879.50"));
	}

	@Test
	void reportGroupsByDayInAscendingOrderAndIncludesDaysWithOnlyExpenses() {
		revenue("10.00", "2026-12-03");
		revenue("5.00", "2026-12-03");
		ledger.addSaleRevenue(UUID.randomUUID(), "60.00", Instant.parse("2026-12-01T12:00:00Z"));
		paidExpense("7.00", "2026-12-01", "2026-12-02");

		ReportResponse report = reports.report("2026-12-01", "2026-12-05", "DAY");

		assertThat(report.periodos()).extracting(ReportResponse.Periodo::periodo)
				.containsExactly("2026-12-01", "2026-12-02", "2026-12-03");
		assertThat(report.periodos().get(0).entradas()).isEqualTo(new BigDecimal("60.00"));
		assertThat(report.periodos().get(0).despesasPagas()).isEqualTo(new BigDecimal("0.00"));
		assertThat(report.periodos().get(1).entradas()).isEqualTo(new BigDecimal("0.00"));
		assertThat(report.periodos().get(1).despesasPagas()).isEqualTo(new BigDecimal("7.00"));
		assertThat(report.periodos().get(1).saldo()).isEqualTo(new BigDecimal("-7.00"));
		assertThat(report.periodos().get(2).entradas()).isEqualTo(new BigDecimal("15.00"));
		assertThat(report.totais().saldo()).isEqualTo(new BigDecimal("68.00"));
	}

	@Test
	void reportWithoutMovementHasNoPeriodsAndZeroTotals() {
		ReportResponse report = reports.report("2026-12-01", "2026-12-31", "MONTH");

		assertThat(report.periodos()).isEmpty();
		assertThat(report.totais().entradas()).isEqualTo(new BigDecimal("0.00"));
		assertThat(report.totais().saldo()).isEqualTo(new BigDecimal("0.00"));
	}

	@Test
	void reportRejectsUnknownOrLowercaseGroupBy() {
		for (String invalid : new String[] { "WEEK", "day", "month", "", null }) {
			assertApi(org.assertj.core.api.Assertions.catchThrowable(
					() -> reports.report("2026-12-01", "2026-12-31", invalid)), "VALIDATION_ERROR");
		}
	}
}
