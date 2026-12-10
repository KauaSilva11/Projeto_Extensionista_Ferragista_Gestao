package br.com.ferragista.financial.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import br.com.ferragista.financial.InMemoryLedger;
import br.com.ferragista.financial.dto.ExpenseView;
import br.com.ferragista.financial.dto.LedgerEntryRequest;
import br.com.ferragista.financial.dto.PageResponse;
import br.com.ferragista.financial.dto.PaymentRequest;
import br.com.ferragista.financial.entity.ExpenseStatus;
import br.com.ferragista.financial.exception.ApiException;

class ExpenseServiceTests {

	private final InMemoryLedger ledger = new InMemoryLedger();
	private final ExpenseService service = new ExpenseService(ledger.expenseRepository);

	private static LedgerEntryRequest request(String descricao, String valor, String data) {
		return new LedgerEntryRequest(descricao, new BigDecimal(valor), data);
	}

	private void assertApi(Throwable thrown, HttpStatus status, String code) {
		assertThat(thrown).isInstanceOfSatisfying(ApiException.class, ex -> {
			assertThat(ex.getStatus()).isEqualTo(status);
			assertThat(ex.getCode()).isEqualTo(code);
		});
	}

	private ExpenseView newExpense(String data) {
		return service.create(UUID.randomUUID(), request("Conta de energia", "320.50", data)).body();
	}

	@Test
	void newExpenseStartsPendingWithoutPaymentDate() {
		CreationResult<ExpenseView> result = service.create(UUID.randomUUID(),
				request("  Conta de energia ", "320.5", "2026-12-05"));

		assertThat(result.created()).isTrue();
		ExpenseView view = result.body();
		assertThat(view.estado()).isEqualTo(ExpenseStatus.PENDENTE);
		assertThat(view.dataPagamento()).isNull();
		assertThat(view.descricao()).isEqualTo("Conta de energia");
		assertThat(view.valor()).isEqualTo(new BigDecimal("320.50"));
		assertThat(view.data()).isEqualTo(LocalDate.of(2026, 12, 5));
		assertThat(view.createdAt().getOffset()).isEqualTo(java.time.ZoneOffset.UTC);
	}

	@Test
	void sameKeyAndSameDataReturnsTheSameExpense() {
		UUID key = UUID.randomUUID();
		CreationResult<ExpenseView> first = service.create(key, request("Energia", "320.50", "2026-12-05"));

		CreationResult<ExpenseView> again = service.create(key, request(" Energia ", "320.5", "2026-12-05"));

		assertThat(again.created()).isFalse();
		assertThat(again.body()).isEqualTo(first.body());
		assertThat(ledger.expenses).hasSize(1);
	}

	@Test
	void replayAfterEditAndAfterPaymentReturnsTheCurrentRepresentation() {
		UUID key = UUID.randomUUID();
		ExpenseView first = service.create(key, request("Energia", "320.50", "2026-12-05")).body();
		service.replace(first.expenseId(), request("Energia (revisada)", "330.00", "2026-12-06"));
		service.pay(first.expenseId(), new PaymentRequest("2026-12-07"));

		CreationResult<ExpenseView> replay = service.create(key, request("Energia", "320.50", "2026-12-05"));

		assertThat(replay.created()).isFalse();
		assertThat(replay.body().expenseId()).isEqualTo(first.expenseId());
		assertThat(replay.body().descricao()).isEqualTo("Energia (revisada)");
		assertThat(replay.body().valor()).isEqualTo(new BigDecimal("330.00"));
		assertThat(replay.body().estado()).isEqualTo(ExpenseStatus.PAGA);
		assertThat(replay.body().dataPagamento()).isEqualTo(LocalDate.of(2026, 12, 7));
		assertThat(ledger.expenses).hasSize(1);
	}

	@Test
	void sameKeyWithDifferentDataIsConflictAndChangesNothing() {
		UUID key = UUID.randomUUID();
		ExpenseView first = service.create(key, request("Energia", "320.50", "2026-12-05")).body();

		for (LedgerEntryRequest different : List.of(request("Água", "320.50", "2026-12-05"),
				request("Energia", "320.51", "2026-12-05"), request("Energia", "320.50", "2026-12-06"))) {
			assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.create(key, different)),
					HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_CONFLICT");
		}

		assertThat(ledger.expenses).hasSize(1);
		assertThat(service.get(first.expenseId())).isEqualTo(first);
	}

	@Test
	void keyIsReleasedWhenTheExpenseIsPhysicallyRemoved() {
		UUID key = UUID.randomUUID();
		ExpenseView first = service.create(key, request("Energia", "320.50", "2026-12-05")).body();
		service.delete(first.expenseId());

		CreationResult<ExpenseView> reused = service.create(key, request("Aluguel", "1000.00", "2026-12-10"));

		assertThat(reused.created()).isTrue();
		assertThat(reused.body().expenseId()).isNotEqualTo(first.expenseId());
		assertThat(ledger.expenses).hasSize(1);
	}

	@Test
	void keysAreScopedPerOperationType() {
		UUID key = UUID.randomUUID();
		RevenueCatalogService revenues = new RevenueCatalogService(ledger.manualRepository, ledger.saleRepository);

		assertThat(revenues.create(key, request("Receita", "10.00", "2026-12-05")).created()).isTrue();
		assertThat(service.create(key, request("Despesa", "20.00", "2026-12-05")).created()).isTrue();

		assertThat(ledger.manualRevenues).hasSize(1);
		assertThat(ledger.expenses).hasSize(1);
	}

	@Test
	void concurrentCreationsWithTheSameKeyAndDataCreateExactlyOneExpense() throws Exception {
		UUID key = UUID.randomUUID();

		List<CreationResult<ExpenseView>> results = runConcurrently(16,
				i -> () -> service.create(key, request("Energia", "320.50", "2026-12-05")));

		assertThat(results.stream().filter(CreationResult::created)).hasSize(1);
		assertThat(results.stream().map(result -> result.body().expenseId()).distinct()).hasSize(1);
		assertThat(ledger.expenses).hasSize(1);
	}

	@Test
	void concurrentCreationsWithTheSameKeyAndDifferentDataLetOneWinAndRejectTheOthers() throws Exception {
		UUID key = UUID.randomUUID();

		List<Object> outcomes = new ArrayList<>(runConcurrently(16, i -> () -> {
			try {
				return service.create(key, request("Energia", (100 + i) + ".00", "2026-12-05"));
			}
			catch (ApiException ex) {
				return ex;
			}
		}));

		assertThat(outcomes.stream().filter(CreationResult.class::isInstance)).hasSize(1);
		assertThat(outcomes.stream().filter(ApiException.class::isInstance)).hasSize(15)
				.allSatisfy(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("IDEMPOTENCY_KEY_CONFLICT"));
		assertThat(ledger.expenses).hasSize(1);
	}

	@Test
	void paymentMarksTheExpensePaidAndAcceptsADateBeforeTheExpenseDate() {
		ExpenseView created = newExpense("2026-12-05");

		ExpenseView paid = service.pay(created.expenseId(), new PaymentRequest("2026-11-20"));

		assertThat(paid.estado()).isEqualTo(ExpenseStatus.PAGA);
		assertThat(paid.dataPagamento()).isEqualTo(LocalDate.of(2026, 11, 20));
		assertThat(paid.data()).isEqualTo(LocalDate.of(2026, 12, 5));
		assertThat(service.get(created.expenseId())).isEqualTo(paid);
	}

	@Test
	void repeatedPaymentWithTheSameDateIsIdempotentAndDifferentDateIsConflict() {
		ExpenseView created = newExpense("2026-12-05");
		ExpenseView paid = service.pay(created.expenseId(), new PaymentRequest("2026-12-07"));

		assertThat(service.pay(created.expenseId(), new PaymentRequest("2026-12-07"))).isEqualTo(paid);
		assertApi(org.assertj.core.api.Assertions.catchThrowable(
				() -> service.pay(created.expenseId(), new PaymentRequest("2026-12-08"))), HttpStatus.CONFLICT,
				"EXPENSE_ALREADY_PAID");
		assertThat(service.get(created.expenseId())).isEqualTo(paid);
	}

	@Test
	void paymentValidatesTheDateAndTheExpenseExistence() {
		ExpenseView created = newExpense("2026-12-05");

		assertApi(org.assertj.core.api.Assertions.catchThrowable(
				() -> service.pay(created.expenseId(), new PaymentRequest("2026-02-30"))), HttpStatus.BAD_REQUEST,
				"VALIDATION_ERROR");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(
				() -> service.pay(UUID.randomUUID(), new PaymentRequest("2026-12-07"))), HttpStatus.NOT_FOUND,
				"EXPENSE_NOT_FOUND");
		assertThat(service.get(created.expenseId()).estado()).isEqualTo(ExpenseStatus.PENDENTE);
	}

	@Test
	void replaceKeepsStateAndPaymentDateForPendingAndPaidExpenses() {
		ExpenseView pending = newExpense("2026-12-05");
		ExpenseView paid = newExpense("2026-12-05");
		service.pay(paid.expenseId(), new PaymentRequest("2026-12-07"));

		ExpenseView pendingEdited = service.replace(pending.expenseId(), request("Nova", "10.00", "2026-12-01"));
		ExpenseView paidEdited = service.replace(paid.expenseId(), request("Nova", "99.90", "2026-12-02"));

		assertThat(pendingEdited.estado()).isEqualTo(ExpenseStatus.PENDENTE);
		assertThat(pendingEdited.dataPagamento()).isNull();
		assertThat(paidEdited.estado()).isEqualTo(ExpenseStatus.PAGA);
		assertThat(paidEdited.dataPagamento()).isEqualTo(LocalDate.of(2026, 12, 7));
		assertThat(paidEdited.valor()).isEqualTo(new BigDecimal("99.90"));
		assertThat(paidEdited.createdAt()).isEqualTo(paid.createdAt());
	}

	@Test
	void paidExpenseCanBeRemoved() {
		ExpenseView paid = newExpense("2026-12-05");
		service.pay(paid.expenseId(), new PaymentRequest("2026-12-07"));

		service.delete(paid.expenseId());

		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.get(paid.expenseId())),
				HttpStatus.NOT_FOUND, "EXPENSE_NOT_FOUND");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.delete(paid.expenseId())),
				HttpStatus.NOT_FOUND, "EXPENSE_NOT_FOUND");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(
				() -> service.replace(paid.expenseId(), request("x", "1.00", "2026-12-01"))), HttpStatus.NOT_FOUND,
				"EXPENSE_NOT_FOUND");
	}

	@Test
	void validationRejectsBadDescriptionAndDates() {
		UUID key = UUID.randomUUID();
		for (LedgerEntryRequest invalid : List.of(request("  ", "10.00", "2026-12-05"),
				request("x".repeat(256), "10.00", "2026-12-05"), request("ok", "10.00", "2026-02-30"))) {
			assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.create(key, invalid)),
					HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		}
		assertThat(ledger.expenses).isEmpty();
	}

	@Test
	void listIsPaginatedAndOrderedByDateDescending() {
		ExpenseView d1 = newExpense("2026-12-01");
		ExpenseView d3 = newExpense("2026-12-03");
		ExpenseView d2 = newExpense("2026-12-02");

		PageResponse<ExpenseView> page0 = service.list(0, 2);
		PageResponse<ExpenseView> page1 = service.list(1, 2);

		assertThat(page0.content()).extracting(ExpenseView::expenseId).containsExactly(d3.expenseId(),
				d2.expenseId());
		assertThat(page1.content()).extracting(ExpenseView::expenseId).containsExactly(d1.expenseId());
		assertThat(page0.totalElements()).isEqualTo(3);
		assertThat(page0.totalPages()).isEqualTo(2);
		assertThat(page0.page()).isZero();
		assertThat(page0.size()).isEqualTo(2);
		for (int[] args : new int[][] { { -1, 20 }, { 0, 0 }, { 0, 101 } }) {
			assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.list(args[0], args[1])),
					HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		}
	}

	private <T> List<T> runConcurrently(int threads, IntFunction<Callable<T>> taskFactory) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		try {
			CountDownLatch ready = new CountDownLatch(threads);
			CountDownLatch go = new CountDownLatch(1);
			List<Future<T>> futures = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				Callable<T> task = taskFactory.apply(i);
				futures.add(pool.submit(() -> {
					ready.countDown();
					go.await();
					return task.call();
				}));
			}
			ready.await();
			go.countDown();
			List<T> results = new ArrayList<>();
			for (Future<T> future : futures) {
				results.add(future.get());
			}
			return results;
		}
		finally {
			pool.shutdownNow();
		}
	}
}
