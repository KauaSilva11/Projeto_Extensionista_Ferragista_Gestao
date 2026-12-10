package br.com.ferragista.financial.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Instant;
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
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import br.com.ferragista.financial.InMemoryLedger;
import br.com.ferragista.financial.dto.LedgerEntryRequest;
import br.com.ferragista.financial.dto.PageResponse;
import br.com.ferragista.financial.dto.RevenueView;
import br.com.ferragista.financial.entity.RevenueOrigin;
import br.com.ferragista.financial.exception.ApiException;

class RevenueCatalogServiceTests {

	private final InMemoryLedger ledger = new InMemoryLedger();
	private final RevenueCatalogService service = new RevenueCatalogService(ledger.manualRepository,
			ledger.saleRepository);

	private static LedgerEntryRequest request(String descricao, String valor, String data) {
		return new LedgerEntryRequest(descricao, new BigDecimal(valor), data);
	}

	private void assertApi(Throwable thrown, HttpStatus status, String code) {
		assertThat(thrown).isInstanceOfSatisfying(ApiException.class, ex -> {
			assertThat(ex.getStatus()).isEqualTo(status);
			assertThat(ex.getCode()).isEqualTo(code);
		});
	}

	@Test
	void firstCreationIsCreatedWithNormalizedData() {
		UUID key = UUID.randomUUID();

		CreationResult<RevenueView> result = service.create(key, request("  Corte de chaves  ", "45", "2026-12-07"));

		assertThat(result.created()).isTrue();
		RevenueView view = result.body();
		assertThat(view.origem()).isEqualTo(RevenueOrigin.MANUAL);
		assertThat(view.saleId()).isNull();
		assertThat(view.descricao()).isEqualTo("Corte de chaves");
		assertThat(view.valor()).isEqualTo(new BigDecimal("45.00"));
		assertThat(view.data()).isEqualTo(LocalDate.of(2026, 12, 7));
		assertThat(view.createdAt().getOffset()).isEqualTo(java.time.ZoneOffset.UTC);
		assertThat(ledger.manualRevenues).hasSize(1);
	}

	@Test
	void sameKeyAndSameDataReturnsTheSameRevenueWithoutCreatingAnother() {
		UUID key = UUID.randomUUID();
		CreationResult<RevenueView> first = service.create(key, request("Corte", "45.00", "2026-12-07"));

		// Mesmos dados: espaços nas pontas e 45 versus 45.00 não contam como diferença.
		CreationResult<RevenueView> again = service.create(key, request(" Corte ", "45", "2026-12-07"));

		assertThat(again.created()).isFalse();
		assertThat(again.body()).isEqualTo(first.body());
		assertThat(ledger.manualRevenues).hasSize(1);
	}

	@Test
	void replayAfterEditReturnsTheCurrentRepresentation() {
		UUID key = UUID.randomUUID();
		CreationResult<RevenueView> first = service.create(key, request("Corte", "45.00", "2026-12-07"));
		service.replace(first.body().revenueId(), request("Corte editado", "50.00", "2026-12-08"));

		// Os dados do reenvio são comparados com os dados ORIGINAIS da criação, não com os atuais.
		CreationResult<RevenueView> replay = service.create(key, request("Corte", "45.00", "2026-12-07"));

		assertThat(replay.created()).isFalse();
		assertThat(replay.body().revenueId()).isEqualTo(first.body().revenueId());
		assertThat(replay.body().descricao()).isEqualTo("Corte editado");
		assertThat(replay.body().valor()).isEqualTo(new BigDecimal("50.00"));
		assertThat(replay.body().data()).isEqualTo(LocalDate.of(2026, 12, 8));
		assertThat(ledger.manualRevenues).hasSize(1);
	}

	@Test
	void sameKeyWithDifferentDataIsConflictAndChangesNothing() {
		UUID key = UUID.randomUUID();
		RevenueView first = service.create(key, request("Corte", "45.00", "2026-12-07")).body();

		for (LedgerEntryRequest different : List.of(request("Outra", "45.00", "2026-12-07"),
				request("Corte", "45.01", "2026-12-07"), request("Corte", "45.00", "2026-12-08"))) {
			assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.create(key, different)),
					HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_CONFLICT");
		}

		assertThat(ledger.manualRevenues).hasSize(1);
		assertThat(service.get(first.revenueId())).isEqualTo(first);
	}

	@Test
	void replayWithEditedDataDoesNotMatchTheOriginal() {
		UUID key = UUID.randomUUID();
		RevenueView first = service.create(key, request("Corte", "45.00", "2026-12-07")).body();
		service.replace(first.revenueId(), request("Editada", "99.00", "2026-12-09"));

		// Reenviar os dados ATUAIS (editados) com a mesma chave é dado diferente do original.
		assertApi(org.assertj.core.api.Assertions.catchThrowable(
				() -> service.create(key, request("Editada", "99.00", "2026-12-09"))), HttpStatus.CONFLICT,
				"IDEMPOTENCY_KEY_CONFLICT");
	}

	@Test
	void keyIsReleasedWhenTheRevenueIsPhysicallyRemoved() {
		UUID key = UUID.randomUUID();
		RevenueView first = service.create(key, request("Corte", "45.00", "2026-12-07")).body();
		service.delete(first.revenueId());
		assertThat(ledger.manualRevenues).isEmpty();

		// Depois da remoção, a chave pode ser reutilizada, até com dados diferentes: cria um novo lançamento.
		CreationResult<RevenueView> reused = service.create(key, request("Outro serviço", "10.00", "2026-12-10"));

		assertThat(reused.created()).isTrue();
		assertThat(reused.body().revenueId()).isNotEqualTo(first.revenueId());
		assertThat(ledger.manualRevenues).hasSize(1);
	}

	@Test
	void concurrentCreationsWithTheSameKeyAndDataCreateExactlyOneRevenue() throws Exception {
		UUID key = UUID.randomUUID();

		List<CreationResult<RevenueView>> results = runConcurrently(16,
				i -> () -> service.create(key, request("Corte", "45.00", "2026-12-07")));

		assertThat(results.stream().filter(CreationResult::created)).hasSize(1);
		assertThat(results.stream().map(result -> result.body().revenueId()).distinct()).hasSize(1);
		assertThat(ledger.manualRevenues).hasSize(1);
	}

	@Test
	void concurrentCreationsWithTheSameKeyAndDifferentDataLetOneWinAndRejectTheOthers() throws Exception {
		UUID key = UUID.randomUUID();

		List<Object> outcomes = new ArrayList<>(runConcurrently(16, i -> () -> {
			try {
				return service.create(key, request("Corte", (10 + i) + ".00", "2026-12-07"));
			}
			catch (ApiException ex) {
				return ex;
			}
		}));

		assertThat(outcomes.stream().filter(CreationResult.class::isInstance)).hasSize(1);
		assertThat(outcomes.stream().filter(ApiException.class::isInstance)).hasSize(15)
				.allSatisfy(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("IDEMPOTENCY_KEY_CONFLICT"));
		assertThat(ledger.manualRevenues).hasSize(1);
	}

	@Test
	void validationRejectsBadDescriptionAndDates() {
		UUID key = UUID.randomUUID();
		String tooLong = "x".repeat(256);
		for (LedgerEntryRequest invalid : List.of(request("   ", "10.00", "2026-12-07"),
				request(tooLong, "10.00", "2026-12-07"), request("ok", "10.00", "2026-02-30"),
				request("ok", "10.00", "2026-13-01"), request("ok", "10.00", "26-12-07"))) {
			assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.create(key, invalid)),
					HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		}
		assertThat(ledger.manualRevenues).isEmpty();
	}

	@Test
	void descriptionOfExactly255CharactersAfterTrimmingIsAccepted() {
		String exact = "x".repeat(255);

		assertThat(service.create(UUID.randomUUID(), request("  " + exact + "  ", "10.00", "2026-12-07")).body()
				.descricao()).isEqualTo(exact);
	}

	@Test
	void pastAndFutureDatesAreAccepted() {
		assertThat(service.create(UUID.randomUUID(), request("Antiga", "10.00", "2001-01-01")).created()).isTrue();
		assertThat(service.create(UUID.randomUUID(), request("Futura", "10.00", "2099-12-31")).created()).isTrue();
	}

	@Test
	void replaceAndDeleteChangeOnlyManualRevenues() {
		RevenueView created = service.create(UUID.randomUUID(), request("Corte", "45.00", "2026-12-07")).body();

		RevenueView replaced = service.replace(created.revenueId(), request("Nova", "12.50", "2026-12-01"));

		assertThat(replaced.revenueId()).isEqualTo(created.revenueId());
		assertThat(replaced.descricao()).isEqualTo("Nova");
		assertThat(replaced.valor()).isEqualTo(new BigDecimal("12.50"));
		assertThat(replaced.createdAt()).isEqualTo(created.createdAt());

		service.delete(created.revenueId());
		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.get(created.revenueId())),
				HttpStatus.NOT_FOUND, "REVENUE_NOT_FOUND");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.delete(created.revenueId())),
				HttpStatus.NOT_FOUND, "REVENUE_NOT_FOUND");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(
				() -> service.replace(created.revenueId(), request("x", "1.00", "2026-12-07"))),
				HttpStatus.NOT_FOUND, "REVENUE_NOT_FOUND");
	}

	@Test
	void saleRevenueIsReadableButReadOnly() {
		UUID saleId = UUID.randomUUID();
		// 2026-12-08T01:30Z é 2026-12-07 22:30 em São Paulo: a data da receita é 2026-12-07.
		ledger.addSaleRevenue(saleId, "60.00", Instant.parse("2026-12-08T01:30:00Z"));

		RevenueView view = service.get(saleId);

		assertThat(view.origem()).isEqualTo(RevenueOrigin.VENDA);
		assertThat(view.revenueId()).isEqualTo(saleId);
		assertThat(view.saleId()).isEqualTo(saleId);
		assertThat(view.descricao()).isNull();
		assertThat(view.valor()).isEqualTo(new BigDecimal("60.00"));
		assertThat(view.createdAt().toInstant()).isEqualTo(Instant.parse("2026-12-08T01:30:00Z"));
		assertThat(view.createdAt().getOffset()).isEqualTo(java.time.ZoneOffset.UTC);
		assertThat(view.data()).isEqualTo(LocalDate.of(2026, 12, 7));

		assertApi(org.assertj.core.api.Assertions.catchThrowable(
				() -> service.replace(saleId, request("x", "1.00", "2026-12-07"))), HttpStatus.CONFLICT,
				"REVENUE_READ_ONLY");
		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.delete(saleId)),
				HttpStatus.CONFLICT, "REVENUE_READ_ONLY");
		assertThat(ledger.saleRevenues).containsKey(saleId);
		assertThat(service.get(saleId)).isEqualTo(view);
	}

	@Test
	void unknownRevenueIsNotFound() {
		assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.get(UUID.randomUUID())),
				HttpStatus.NOT_FOUND, "REVENUE_NOT_FOUND");
	}

	@Test
	void listMergesManualAndSaleRevenuesByDateDescendingAndPaginates() {
		// Datas (São Paulo): manual 12-05, manual 12-03, venda 12-04, venda 12-01, manual 12-04 (mais antigo que a venda)
		RevenueView m1 = service.create(UUID.randomUUID(), request("m1", "1.00", "2026-12-05")).body();
		RevenueView m2 = service.create(UUID.randomUUID(), request("m2", "2.00", "2026-12-03")).body();
		UUID s1 = UUID.randomUUID();
		UUID s2 = UUID.randomUUID();
		ledger.addSaleRevenue(s1, "10.00", Instant.parse("2026-12-04T15:00:00Z"));
		ledger.addSaleRevenue(s2, "20.00", Instant.parse("2026-12-01T15:00:00Z"));

		PageResponse<RevenueView> all = service.list(0, 20);

		assertThat(all.totalElements()).isEqualTo(4);
		assertThat(all.totalPages()).isEqualTo(1);
		assertThat(all.content()).extracting(RevenueView::revenueId)
				.containsExactly(m1.revenueId(), s1, m2.revenueId(), s2);

		PageResponse<RevenueView> page0 = service.list(0, 3);
		PageResponse<RevenueView> page1 = service.list(1, 3);
		assertThat(page0.content()).extracting(RevenueView::revenueId)
				.containsExactly(m1.revenueId(), s1, m2.revenueId());
		assertThat(page0.page()).isZero();
		assertThat(page0.size()).isEqualTo(3);
		assertThat(page0.totalElements()).isEqualTo(4);
		assertThat(page0.totalPages()).isEqualTo(2);
		assertThat(page1.content()).extracting(RevenueView::revenueId).containsExactly(s2);
		assertThat(service.list(2, 3).content()).isEmpty();
	}

	@Test
	void listUsesTheDocumentedSortOnBothSources() {
		ledger.addSaleRevenue(UUID.randomUUID(), "10.00", Instant.parse("2026-12-04T15:00:00Z"));
		service.create(UUID.randomUUID(), request("m", "1.00", "2026-12-05"));

		service.list(0, 20);

		ArgumentCaptor<Pageable> manual = ArgumentCaptor.forClass(Pageable.class);
		ArgumentCaptor<Pageable> sale = ArgumentCaptor.forClass(Pageable.class);
		verify(ledger.manualRepository).findAllBy(manual.capture());
		verify(ledger.saleRepository).findAllBy(sale.capture());
		assertThat(manual.getValue().getSort().stream().map(o -> o.getProperty() + ":" + o.getDirection()).toList())
				.containsExactly("revenueDate:DESC", "createdAt:DESC", "id:DESC");
		assertThat(sale.getValue().getSort().stream().map(o -> o.getProperty() + ":" + o.getDirection()).toList())
				.containsExactly("createdAt:DESC", "saleId:DESC");
		assertThat(manual.getValue().getSort().getOrderFor("revenueDate").getDirection())
				.isEqualTo(Sort.Direction.DESC);
	}

	@Test
	void listRejectsInvalidPageAndSize() {
		for (int[] args : new int[][] { { -1, 20 }, { 0, 0 }, { 0, 101 }, { 0, -1 } }) {
			assertApi(org.assertj.core.api.Assertions.catchThrowable(() -> service.list(args[0], args[1])),
					HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
		}
		assertThatThrownBy(() -> service.list(0, 101)).isInstanceOf(ApiException.class);
		verify(ledger.manualRepository, org.mockito.Mockito.never()).findAllBy(any());
	}

	@Test
	void emptyListReturnsEmptyPage() {
		PageResponse<RevenueView> page = service.list(0, 20);

		assertThat(page.content()).isEmpty();
		assertThat(page.totalElements()).isZero();
		assertThat(page.totalPages()).isZero();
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
