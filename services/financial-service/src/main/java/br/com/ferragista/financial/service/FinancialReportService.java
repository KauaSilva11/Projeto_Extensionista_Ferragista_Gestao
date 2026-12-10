package br.com.ferragista.financial.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.financial.dto.CashFlowResponse;
import br.com.ferragista.financial.dto.DatedAmount;
import br.com.ferragista.financial.dto.ReportResponse;
import br.com.ferragista.financial.dto.RevenueView;
import br.com.ferragista.financial.entity.ExpenseStatus;
import br.com.ferragista.financial.exception.ApiException;
import br.com.ferragista.financial.repository.ExpenseRepository;
import br.com.ferragista.financial.repository.ManualRevenueRepository;
import br.com.ferragista.financial.repository.RevenueRepository;

/**
 * Fluxo de caixa e relatórios (seções 18.5 e 18.6). Entradas: receitas manuais e de venda pela data da receita.
 * Saídas: somente despesas {@code PAGA}, pela data de pagamento. Período inclusivo. Sempre calculado sobre o estado
 * atual dos registros.
 */
@Service
public class FinancialReportService {

	private static final ZoneId ZONE = RevenueView.BUSINESS_ZONE;

	private final ManualRevenueRepository manualRepository;
	private final RevenueRepository saleRepository;
	private final ExpenseRepository expenseRepository;

	public FinancialReportService(ManualRevenueRepository manualRepository, RevenueRepository saleRepository,
			ExpenseRepository expenseRepository) {
		this.manualRepository = manualRepository;
		this.saleRepository = saleRepository;
		this.expenseRepository = expenseRepository;
	}

	@Transactional(readOnly = true)
	public CashFlowResponse cashFlow(String startText, String endText) {
		Period period = Period.parse(startText, endText);
		Movements movements = load(period);
		Totals totals = Totals.of(movements.revenues(), movements.paidExpenses());
		return new CashFlowResponse(period.start(), period.end(), totals.entradas(), totals.despesasPagas(),
				totals.saldo());
	}

	@Transactional(readOnly = true)
	public ReportResponse report(String startText, String endText, String groupBy) {
		Period period = Period.parse(startText, endText);
		Function<LocalDate, String> key = switch (groupBy == null ? "" : groupBy) {
			case "DAY" -> LocalDate::toString;
			case "MONTH" -> date -> YearMonth.from(date).toString();
			default -> throw LedgerRules.invalid("groupBy: deve ser DAY ou MONTH");
		};
		Movements movements = load(period);

		// Chaves AAAA-MM-DD e AAAA-MM ordenam cronologicamente em ordem lexicográfica.
		Map<String, List<DatedAmount>> revenuesByPeriod = new TreeMap<>();
		Map<String, List<DatedAmount>> expensesByPeriod = new TreeMap<>();
		movements.revenues().forEach(item -> revenuesByPeriod.computeIfAbsent(key.apply(item.date()),
				k -> new ArrayList<>()).add(item));
		movements.paidExpenses().forEach(item -> expensesByPeriod.computeIfAbsent(key.apply(item.date()),
				k -> new ArrayList<>()).add(item));

		Set<String> periodKeys = new TreeSet<>(revenuesByPeriod.keySet());
		periodKeys.addAll(expensesByPeriod.keySet());
		List<ReportResponse.Periodo> periods = new ArrayList<>();
		for (String periodKey : periodKeys) {
			Totals totals = Totals.of(revenuesByPeriod.getOrDefault(periodKey, List.of()),
					expensesByPeriod.getOrDefault(periodKey, List.of()));
			periods.add(new ReportResponse.Periodo(periodKey, totals.entradas(), totals.despesasPagas(),
					totals.saldo()));
		}
		Totals all = Totals.of(movements.revenues(), movements.paidExpenses());
		return new ReportResponse(period.start(), period.end(), groupBy, periods,
				new ReportResponse.Totais(all.entradas(), all.despesasPagas(), all.saldo()));
	}

	private Movements load(Period period) {
		List<DatedAmount> revenues = new ArrayList<>(manualRepository.findAmountsBetween(period.start(),
				period.end()));
		// A data das receitas de venda é a do instante de criação em America/Sao_Paulo: o intervalo de datas
		// inclusivo vira o intervalo de instantes [início de start, início de end + 1 dia) nesse fuso.
		saleRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
				period.start().atStartOfDay(ZONE).toInstant(), period.end().plusDays(1).atStartOfDay(ZONE).toInstant())
				.forEach(sale -> revenues.add(new DatedAmount(RevenueView.saleRevenueDate(sale), sale.getTotalAmount())));
		List<DatedAmount> expenses = expenseRepository.findAmountsByStatusAndPaymentDateBetween(ExpenseStatus.PAGA,
				period.start(), period.end());
		return new Movements(revenues, expenses);
	}

	private record Movements(List<DatedAmount> revenues, List<DatedAmount> paidExpenses) {
	}

	private record Period(LocalDate start, LocalDate end) {

		static Period parse(String startText, String endText) {
			LocalDate start = LedgerRules.parseDate("startDate", startText);
			LocalDate end = LedgerRules.parseDate("endDate", endText);
			if (start.isAfter(end)) {
				throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
						"startDate: não pode ser posterior a endDate");
			}
			return new Period(start, end);
		}
	}

	private record Totals(BigDecimal entradas, BigDecimal despesasPagas, BigDecimal saldo) {

		static Totals of(List<DatedAmount> revenues, List<DatedAmount> paidExpenses) {
			BigDecimal in = sum(revenues);
			BigDecimal out = sum(paidExpenses);
			return new Totals(in, out, in.subtract(out));
		}

		private static BigDecimal sum(List<DatedAmount> items) {
			BigDecimal total = BigDecimal.ZERO.setScale(2);
			for (DatedAmount item : items) {
				total = total.add(item.amount());
			}
			return total.setScale(2);
		}
	}
}
