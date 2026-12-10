package br.com.ferragista.financial;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import br.com.ferragista.financial.dto.DatedAmount;
import br.com.ferragista.financial.entity.Expense;
import br.com.ferragista.financial.entity.ExpenseStatus;
import br.com.ferragista.financial.entity.ManualRevenue;
import br.com.ferragista.financial.entity.Revenue;
import br.com.ferragista.financial.repository.ExpenseRepository;
import br.com.ferragista.financial.repository.ManualRevenueRepository;
import br.com.ferragista.financial.repository.RevenueRepository;

/**
 * Repositórios em memória que imitam o banco o suficiente para testar as regras sem PostgreSQL: a restrição
 * única de {@code idempotency_key} é verificada e gravada de forma atômica (como o índice único), a remoção é
 * física e as consultas respeitam a ordenação e os intervalos do contrato. Não substituem teste com PostgreSQL.
 */
public final class InMemoryLedger {

	public final Map<UUID, ManualRevenue> manualRevenues = new ConcurrentHashMap<>();
	public final Map<UUID, Expense> expenses = new ConcurrentHashMap<>();
	public final Map<UUID, Revenue> saleRevenues = new ConcurrentHashMap<>();

	public final ManualRevenueRepository manualRepository = mock(ManualRevenueRepository.class);
	public final ExpenseRepository expenseRepository = mock(ExpenseRepository.class);
	public final RevenueRepository saleRepository = mock(RevenueRepository.class);

	private final Object manualLock = new Object();
	private final Object expenseLock = new Object();

	private static final Comparator<ManualRevenue> MANUAL_ORDER = Comparator
			.comparing(ManualRevenue::getRevenueDate).thenComparing(ManualRevenue::getCreatedAt)
			.thenComparing(ManualRevenue::getId).reversed();

	private static final Comparator<Expense> EXPENSE_ORDER = Comparator.comparing(Expense::getExpenseDate)
			.thenComparing(Expense::getCreatedAt).thenComparing(Expense::getId).reversed();

	private static final Comparator<Revenue> SALE_ORDER = Comparator.comparing(Revenue::getCreatedAt)
			.thenComparing(Revenue::getSaleId).reversed();

	public InMemoryLedger() {
		configureManual();
		configureExpenses();
		configureSales();
	}

	public void addSaleRevenue(UUID saleId, String amount, Instant createdAt) {
		saleRevenues.put(saleId, new Revenue(saleId, new java.math.BigDecimal(amount), createdAt));
	}

	private void configureManual() {
		when(manualRepository.saveAndFlush(any(ManualRevenue.class))).thenAnswer(invocation -> {
			ManualRevenue revenue = invocation.getArgument(0);
			synchronized (manualLock) {
				boolean keyInUse = manualRevenues.values().stream()
						.anyMatch(existing -> existing.getIdempotencyKey().equals(revenue.getIdempotencyKey()));
				if (keyInUse) {
					throw new DataIntegrityViolationException("uq_manual_revenues_idempotency_key");
				}
				manualRevenues.put(revenue.getId(), revenue);
			}
			return revenue;
		});
		when(manualRepository.findByIdempotencyKey(any(UUID.class))).thenAnswer(invocation -> manualRevenues.values()
				.stream().filter(existing -> existing.getIdempotencyKey().equals(invocation.getArgument(0)))
				.findFirst());
		when(manualRepository.findById(any(UUID.class)))
				.thenAnswer(invocation -> Optional.ofNullable(manualRevenues.get(invocation.<UUID>getArgument(0))));
		when(manualRepository.findByIdForUpdate(any(UUID.class)))
				.thenAnswer(invocation -> Optional.ofNullable(manualRevenues.get(invocation.<UUID>getArgument(0))));
		doAnswer(invocation -> {
			manualRevenues.remove(invocation.<ManualRevenue>getArgument(0).getId());
			return null;
		}).when(manualRepository).delete(any(ManualRevenue.class));
		when(manualRepository.count()).thenAnswer(invocation -> (long) manualRevenues.size());
		when(manualRepository.findAllBy(any(Pageable.class))).thenAnswer(invocation -> manualRevenues.values()
				.stream().sorted(MANUAL_ORDER).limit(invocation.<Pageable>getArgument(0).getPageSize()).toList());
		when(manualRepository.findAmountsBetween(any(LocalDate.class), any(LocalDate.class)))
				.thenAnswer(invocation -> {
					LocalDate start = invocation.getArgument(0);
					LocalDate end = invocation.getArgument(1);
					return manualRevenues.values().stream()
							.filter(r -> !r.getRevenueDate().isBefore(start) && !r.getRevenueDate().isAfter(end))
							.map(r -> new DatedAmount(r.getRevenueDate(), r.getAmount())).toList();
				});
	}

	private void configureExpenses() {
		when(expenseRepository.saveAndFlush(any(Expense.class))).thenAnswer(invocation -> {
			Expense expense = invocation.getArgument(0);
			synchronized (expenseLock) {
				boolean keyInUse = expenses.values().stream()
						.anyMatch(existing -> existing.getIdempotencyKey().equals(expense.getIdempotencyKey()));
				if (keyInUse) {
					throw new DataIntegrityViolationException("uq_expenses_idempotency_key");
				}
				expenses.put(expense.getId(), expense);
			}
			return expense;
		});
		when(expenseRepository.findByIdempotencyKey(any(UUID.class))).thenAnswer(invocation -> expenses.values()
				.stream().filter(existing -> existing.getIdempotencyKey().equals(invocation.getArgument(0)))
				.findFirst());
		when(expenseRepository.findById(any(UUID.class)))
				.thenAnswer(invocation -> Optional.ofNullable(expenses.get(invocation.<UUID>getArgument(0))));
		when(expenseRepository.findByIdForUpdate(any(UUID.class)))
				.thenAnswer(invocation -> Optional.ofNullable(expenses.get(invocation.<UUID>getArgument(0))));
		doAnswer(invocation -> {
			expenses.remove(invocation.<Expense>getArgument(0).getId());
			return null;
		}).when(expenseRepository).delete(any(Expense.class));
		when(expenseRepository.findAll(any(Pageable.class))).thenAnswer(invocation -> {
			Pageable pageable = invocation.getArgument(0);
			List<Expense> sorted = expenses.values().stream().sorted(EXPENSE_ORDER).toList();
			int from = (int) Math.min(pageable.getOffset(), sorted.size());
			int to = Math.min(sorted.size(), from + pageable.getPageSize());
			return new PageImpl<>(sorted.subList(from, to), PageRequest.of(pageable.getPageNumber(),
					pageable.getPageSize()), sorted.size());
		});
		when(expenseRepository.findAmountsByStatusAndPaymentDateBetween(any(ExpenseStatus.class),
				any(LocalDate.class), any(LocalDate.class))).thenAnswer(invocation -> {
					ExpenseStatus status = invocation.getArgument(0);
					LocalDate start = invocation.getArgument(1);
					LocalDate end = invocation.getArgument(2);
					return expenses.values().stream()
							.filter(e -> e.getStatus() == status && e.getPaymentDate() != null
									&& !e.getPaymentDate().isBefore(start) && !e.getPaymentDate().isAfter(end))
							.map(e -> new DatedAmount(e.getPaymentDate(), e.getAmount())).toList();
				});
	}

	private void configureSales() {
		when(saleRepository.findById(any(UUID.class)))
				.thenAnswer(invocation -> Optional.ofNullable(saleRevenues.get(invocation.<UUID>getArgument(0))));
		when(saleRepository.existsById(any(UUID.class)))
				.thenAnswer(invocation -> saleRevenues.containsKey(invocation.<UUID>getArgument(0)));
		when(saleRepository.count()).thenAnswer(invocation -> (long) saleRevenues.size());
		when(saleRepository.findAllBy(any(Pageable.class))).thenAnswer(invocation -> saleRevenues.values().stream()
				.sorted(SALE_ORDER).limit(invocation.<Pageable>getArgument(0).getPageSize()).toList());
		when(saleRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(any(Instant.class),
				any(Instant.class))).thenAnswer(invocation -> {
					Instant from = invocation.getArgument(0);
					Instant to = invocation.getArgument(1);
					return saleRevenues.values().stream()
							.filter(r -> !r.getCreatedAt().isBefore(from) && r.getCreatedAt().isBefore(to)).toList();
				});
	}
}
