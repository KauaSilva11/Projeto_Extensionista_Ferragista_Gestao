package br.com.ferragista.financial.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;

import br.com.ferragista.financial.InMemoryRevenues;
import br.com.ferragista.financial.dto.CreateRevenueRequest;
import br.com.ferragista.financial.entity.Revenue;
import br.com.ferragista.financial.exception.ApiException;
import br.com.ferragista.financial.repository.RevenueRepository;

class RevenueServiceTests {

	private final ConcurrentHashMap<UUID, Revenue> store = new ConcurrentHashMap<>();
	private final RevenueRepository repository = InMemoryRevenues.repository(store);
	private final RevenueService service = new RevenueService(repository);

	private final UUID saleId = UUID.randomUUID();

	@Test
	void firstWriteIsCreatedWithTwoDecimals() {
		RevenueService.Result result = service.register(new CreateRevenueRequest(saleId, new BigDecimal("60")));

		assertThat(result.created()).isTrue();
		assertThat(result.revenue().saleId()).isEqualTo(saleId);
		assertThat(result.revenue().valorTotal()).isEqualTo(new BigDecimal("60.00"));
		assertThat(result.revenue().createdAt().getOffset()).isEqualTo(java.time.ZoneOffset.UTC);
		assertThat(store).hasSize(1);
	}

	@Test
	void uniquenessIsDecidedByTheInsertNotByAPriorLookup() {
		service.register(new CreateRevenueRequest(saleId, new BigDecimal("60.00")));

		InOrder order = inOrder(repository);
		order.verify(repository).insertIfAbsent(saleId, new BigDecimal("60.00"));
		order.verify(repository).findById(saleId);
		verify(repository, never()).existsById(any());
		verify(repository, never()).save(any());
	}

	@Test
	void repeatWithSameValueReturnsExistingRevenueWithoutDuplicating() {
		RevenueService.Result first = service.register(new CreateRevenueRequest(saleId, new BigDecimal("60.00")));

		// 60 e 60.00 representam o mesmo valor.
		RevenueService.Result again = service.register(new CreateRevenueRequest(saleId, new BigDecimal("60")));

		assertThat(again.created()).isFalse();
		assertThat(again.revenue()).isEqualTo(first.revenue());
		assertThat(store).hasSize(1);
	}

	@Test
	void differentValueIsConflictAndDoesNotChangeTheExistingRevenue() {
		RevenueService.Result first = service.register(new CreateRevenueRequest(saleId, new BigDecimal("60.00")));

		assertThatThrownBy(() -> service.register(new CreateRevenueRequest(saleId, new BigDecimal("60.01"))))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(ex.getCode()).isEqualTo("SALE_ID_CONFLICT");
				});

		assertThat(store.get(saleId).getTotalAmount()).isEqualByComparingTo("60.00");
		assertThat(store.get(saleId).getCreatedAt().atOffset(java.time.ZoneOffset.UTC))
				.isEqualTo(first.revenue().createdAt());
		assertThat(store).hasSize(1);
	}

	@Test
	void concurrentIdenticalRequestsCreateExactlyOneRevenue() throws Exception {
		int threads = 16;
		List<RevenueService.Result> results = runConcurrently(threads,
				i -> () -> service.register(new CreateRevenueRequest(saleId, new BigDecimal("60.00"))));

		assertThat(results).hasSize(threads);
		assertThat(results.stream().filter(RevenueService.Result::created)).hasSize(1);
		assertThat(results.stream().map(result -> result.revenue().createdAt()).distinct()).hasSize(1);
		assertThat(store).hasSize(1);
	}

	@Test
	void concurrentRequestsWithDifferentValuesLetOneWinAndRejectTheOthers() throws Exception {
		int threads = 16;
		List<Object> outcomes = new ArrayList<>(runConcurrently(threads, i -> () -> {
			try {
				return service.register(new CreateRevenueRequest(saleId, new BigDecimal(10 + i + ".00")));
			}
			catch (ApiException ex) {
				return ex;
			}
		}));

		assertThat(outcomes.stream().filter(RevenueService.Result.class::isInstance)).hasSize(1);
		assertThat(outcomes.stream().filter(ApiException.class::isInstance)).hasSize(threads - 1)
				.allSatisfy(outcome -> assertThat(((ApiException) outcome).getCode()).isEqualTo("SALE_ID_CONFLICT"));
		assertThat(store).hasSize(1);
	}

	private <T> List<T> runConcurrently(int threads, java.util.function.IntFunction<Callable<T>> taskFactory)
			throws Exception {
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
