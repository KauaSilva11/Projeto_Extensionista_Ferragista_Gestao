package br.com.ferragista.sales.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;

import br.com.ferragista.sales.client.FinancialClient;
import br.com.ferragista.sales.client.FinancialClient.RevenueResult;
import br.com.ferragista.sales.client.StockClient;
import br.com.ferragista.sales.client.StockClient.CompensationResult;
import br.com.ferragista.sales.client.StockContract;
import br.com.ferragista.sales.client.StockReservationResult;
import br.com.ferragista.sales.dto.CreateSaleRequest;
import br.com.ferragista.sales.dto.RequestedItem;
import br.com.ferragista.sales.dto.SaleResponse;
import br.com.ferragista.sales.entity.SaleStatus;
import br.com.ferragista.sales.exception.ApiException;
import br.com.ferragista.sales.exception.StockShortage;

class SaleServiceTests {

	private static final String AUTH = "Bearer token-original";

	private final SaleRecorder recorder = mock(SaleRecorder.class);
	private final StockClient stockClient = mock(StockClient.class);
	private final FinancialClient financialClient = mock(FinancialClient.class);
	private final SaleService service = new SaleService(recorder, stockClient, financialClient);

	private final UUID userId = UUID.randomUUID();
	private final UUID productA = UUID.randomUUID();
	private final UUID productB = UUID.randomUUID();

	private CreateSaleRequest request() {
		return new CreateSaleRequest(List.of(
				new CreateSaleRequest.Item(productA, new BigDecimal("2")),
				new CreateSaleRequest.Item(productB, new BigDecimal("3"))));
	}

	private List<RequestedItem> requestedItems() {
		return List.of(new RequestedItem(productA, 2), new RequestedItem(productB, 3));
	}

	/** Resposta do estoque com os itens em ordem diferente da do pedido. */
	private StockReservationResult.Confirmed confirmedReversed() {
		return new StockReservationResult.Confirmed(new StockContract.ReserveResponse(null, List.of(
				new StockContract.ReserveResponse.Item(productB, 3, new BigDecimal("0.10")),
				new StockContract.ReserveResponse.Item(productA, 2, new BigDecimal("19.99")))));
	}

	private UUID savedSaleId() {
		ArgumentCaptor<UUID> captor = ArgumentCaptor.forClass(UUID.class);
		verify(recorder).createPending(captor.capture(), eq(userId), eq(requestedItems()));
		return captor.getValue();
	}

	/** O estoque ecoa o saleId do pedido, como o contrato exige. */
	private void stockReturns(StockReservationResult... results) {
		var stubbing = when(stockClient.reserve(eq(AUTH), any(UUID.class), anyList()));
		StockReservationResult first = results[0];
		org.mockito.stubbing.OngoingStubbing<StockReservationResult> chain = stubbing
				.thenAnswer(invocation -> withSaleId(first, invocation.getArgument(1)));
		for (int i = 1; i < results.length; i++) {
			StockReservationResult next = results[i];
			chain = chain.thenAnswer(invocation -> withSaleId(next, invocation.getArgument(1)));
		}
	}

	private static StockReservationResult withSaleId(StockReservationResult result, UUID saleId) {
		if (result instanceof StockReservationResult.Confirmed confirmed) {
			return new StockReservationResult.Confirmed(
					new StockContract.ReserveResponse(saleId, confirmed.response().itens()));
		}
		return result;
	}

	private ApiException failure() {
		Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
				() -> service.create(request(), AUTH, userId));
		assertThat(thrown).isInstanceOf(ApiException.class);
		return (ApiException) thrown;
	}

	@Test
	void completesSaleMatchingPricesByProductIdAndSummingWithBigDecimal() {
		stockReturns(confirmedReversed());
		when(financialClient.registerRevenue(eq(AUTH), any(UUID.class), any(BigDecimal.class)))
				.thenReturn(RevenueResult.REGISTERED);

		SaleResponse response = service.create(request(), AUTH, userId);

		UUID saleId = savedSaleId();
		assertThat(response.saleId()).isEqualTo(saleId);
		assertThat(response.estado()).isEqualTo(SaleStatus.CONCLUIDA);
		assertThat(response.itens()).containsExactly(
				new SaleResponse.Item(productA, 2, new BigDecimal("19.99")),
				new SaleResponse.Item(productB, 3, new BigDecimal("0.10")));
		// 2 x 19.99 + 3 x 0.10 = 40.28 (exato em BigDecimal)
		assertThat(response.valorTotal()).isEqualTo(new BigDecimal("40.28"));

		InOrder order = inOrder(recorder, stockClient, financialClient);
		order.verify(recorder).createPending(saleId, userId, requestedItems());
		order.verify(stockClient).reserve(AUTH, saleId, requestedItems());
		order.verify(recorder).recordStockConfirmed(eq(saleId), eq(Map.of(productA, new BigDecimal("19.99"),
				productB, new BigDecimal("0.10"))), eq(new BigDecimal("40.28")));
		order.verify(financialClient).registerRevenue(AUTH, saleId, new BigDecimal("40.28"));
		order.verify(recorder).updateStatus(saleId, SaleStatus.CONCLUIDA, null);
		verify(stockClient, never()).compensate(any(), any());
	}

	@Test
	void insufficientStockRejectsSaleWithoutTouchingFinancialOrCompensation() {
		List<StockShortage> shortages = List.of(new StockShortage(productA, 2, 1));
		stockReturns(new StockReservationResult.InsufficientStock(shortages));

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
		assertThat(ex.getCode()).isEqualTo("INSUFFICIENT_STOCK");
		assertThat(ex.getSaleId()).isEqualTo(saleId);
		assertThat(ex.getDetalhes()).isEqualTo(shortages);
		verify(recorder).updateStatus(saleId, SaleStatus.REJEITADA, SaleService.REASON_INSUFFICIENT_STOCK);
		verifyNoInteractions(financialClient);
		verify(stockClient, never()).compensate(any(), any());
		verify(stockClient, times(1)).reserve(any(), any(), anyList());
	}

	@Test
	void productNotFoundDoesNotCompleteSale() {
		stockReturns(new StockReservationResult.ProductNotFound());

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(ex.getCode()).isEqualTo("PRODUCT_NOT_FOUND");
		assertThat(ex.getSaleId()).isEqualTo(saleId);
		verify(recorder).updateStatus(saleId, SaleStatus.REJEITADA, SaleService.REASON_PRODUCT_NOT_FOUND);
		verifyNoInteractions(financialClient);
		verify(stockClient, never()).compensate(any(), any());
	}

	@Test
	void ambiguousStockResultIsRetriedOnceWithSameSaleIdAndItemsThenCompletes() {
		stockReturns(new StockReservationResult.Unconfirmed(true, "timeout"), confirmedReversed());
		when(financialClient.registerRevenue(eq(AUTH), any(UUID.class), any(BigDecimal.class)))
				.thenReturn(RevenueResult.REGISTERED);

		SaleResponse response = service.create(request(), AUTH, userId);

		UUID saleId = savedSaleId();
		assertThat(response.estado()).isEqualTo(SaleStatus.CONCLUIDA);
		verify(stockClient, times(2)).reserve(AUTH, saleId, requestedItems());
		InOrder order = inOrder(recorder);
		order.verify(recorder).updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO,
				SaleService.REASON_STOCK_UNCONFIRMED);
		order.verify(recorder).recordStockConfirmed(eq(saleId), any(), any());
		order.verify(recorder).updateStatus(saleId, SaleStatus.CONCLUIDA, null);
	}

	@Test
	void stockStillUnconfirmedAfterOneRetryStopsAndKeepsReconciliation() {
		stockReturns(new StockReservationResult.Unconfirmed(true, "timeout"),
				new StockReservationResult.Unconfirmed(true, "timeout"));

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		assertThat(ex.getSaleId()).isEqualTo(saleId);
		verify(stockClient, times(2)).reserve(AUTH, saleId, requestedItems());
		verify(recorder, never()).updateStatus(eq(saleId), eq(SaleStatus.CANCELADA), any());
		verify(recorder, never()).updateStatus(eq(saleId), eq(SaleStatus.CONCLUIDA), any());
		verifyNoInteractions(financialClient);
		verify(stockClient, never()).compensate(any(), any());
	}

	@Test
	void definitiveStockAnswerAfterRetryIsHonored() {
		stockReturns(new StockReservationResult.Unconfirmed(true, "CONCURRENT_OPERATION"),
				new StockReservationResult.InsufficientStock(List.of(new StockShortage(productA, 2, 0))));

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
		verify(recorder).updateStatus(saleId, SaleStatus.REJEITADA, SaleService.REASON_INSUFFICIENT_STOCK);
		verifyNoInteractions(financialClient);
	}

	@Test
	void nonRetryableStockFailureIsNotRetried() {
		stockReturns(new StockReservationResult.Unconfirmed(false, "HTTP 401"));

		ApiException ex = failure();

		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		verify(stockClient, times(1)).reserve(any(), any(), anyList());
		verifyNoInteractions(financialClient);
	}

	static Stream<Arguments> inconsistentStockResponses() {
		UUID a = UUID.fromString("00000000-0000-0000-0000-00000000000a");
		UUID b = UUID.fromString("00000000-0000-0000-0000-00000000000b");
		return Stream.of(
				Arguments.of("item ausente", List.of(
						new StockContract.ReserveResponse.Item(a, 2, new BigDecimal("1.00")))),
				Arguments.of("produto estranho", List.of(
						new StockContract.ReserveResponse.Item(a, 2, new BigDecimal("1.00")),
						new StockContract.ReserveResponse.Item(UUID.randomUUID(), 3, new BigDecimal("1.00")))),
				Arguments.of("quantidade diferente", List.of(
						new StockContract.ReserveResponse.Item(a, 2, new BigDecimal("1.00")),
						new StockContract.ReserveResponse.Item(b, 9, new BigDecimal("1.00")))),
				Arguments.of("preço zero", List.of(
						new StockContract.ReserveResponse.Item(a, 2, new BigDecimal("1.00")),
						new StockContract.ReserveResponse.Item(b, 3, BigDecimal.ZERO))),
				Arguments.of("preço ausente", List.of(
						new StockContract.ReserveResponse.Item(a, 2, new BigDecimal("1.00")),
						new StockContract.ReserveResponse.Item(b, 3, null))),
				Arguments.of("preço com mais de 2 casas", List.of(
						new StockContract.ReserveResponse.Item(a, 2, new BigDecimal("1.00")),
						new StockContract.ReserveResponse.Item(b, 3, new BigDecimal("1.001")))),
				Arguments.of("item repetido", List.of(
						new StockContract.ReserveResponse.Item(a, 2, new BigDecimal("1.00")),
						new StockContract.ReserveResponse.Item(a, 2, new BigDecimal("1.00")))));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("inconsistentStockResponses")
	void stockResponseThatDoesNotMatchTheRequestKeepsReconciliation(String description,
			List<StockContract.ReserveResponse.Item> returned) {
		UUID a = UUID.fromString("00000000-0000-0000-0000-00000000000a");
		UUID b = UUID.fromString("00000000-0000-0000-0000-00000000000b");
		CreateSaleRequest request = new CreateSaleRequest(List.of(
				new CreateSaleRequest.Item(a, new BigDecimal("2")),
				new CreateSaleRequest.Item(b, new BigDecimal("3"))));
		when(stockClient.reserve(eq(AUTH), any(UUID.class), anyList())).thenAnswer(invocation -> {
			UUID saleId = invocation.getArgument(1);
			return new StockReservationResult.Confirmed(new StockContract.ReserveResponse(saleId, returned));
		});

		Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(
				() -> service.create(request, AUTH, userId));

		assertThat(thrown).isInstanceOf(ApiException.class);
		ApiException ex = (ApiException) thrown;
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		verify(recorder, never()).recordStockConfirmed(any(), any(), any());
		verifyNoInteractions(financialClient);
		verify(stockClient, never()).compensate(any(), any());
	}

	@Test
	void stockResponseForDifferentSaleIdKeepsReconciliation() {
		when(stockClient.reserve(eq(AUTH), any(UUID.class), anyList()))
				.thenReturn(new StockReservationResult.Confirmed(new StockContract.ReserveResponse(UUID.randomUUID(),
						List.of(new StockContract.ReserveResponse.Item(productA, 2, BigDecimal.ONE),
								new StockContract.ReserveResponse.Item(productB, 3, BigDecimal.ONE)))));

		ApiException ex = failure();

		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		verifyNoInteractions(financialClient);
	}

	@Test
	void revenueFailureCompensatesStockAndCancelsSale() {
		stockReturns(confirmedReversed());
		when(financialClient.registerRevenue(eq(AUTH), any(UUID.class), any(BigDecimal.class)))
				.thenReturn(RevenueResult.FAILED);
		when(stockClient.compensate(eq(AUTH), any(UUID.class))).thenReturn(CompensationResult.COMPENSATED);

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(ex.getEstado()).isEqualTo(SaleStatus.CANCELADA);
		assertThat(ex.getSaleId()).isEqualTo(saleId);
		InOrder order = inOrder(recorder, stockClient, financialClient);
		order.verify(stockClient).reserve(AUTH, saleId, requestedItems());
		order.verify(recorder).recordStockConfirmed(eq(saleId), any(), any());
		order.verify(financialClient).registerRevenue(eq(AUTH), eq(saleId), any());
		order.verify(stockClient).compensate(AUTH, saleId);
		order.verify(recorder).updateStatus(saleId, SaleStatus.CANCELADA, SaleService.REASON_REVENUE_FAILED);
	}

	@Test
	void failedCompensationKeepsReconciliationAndNeverCancels() {
		stockReturns(confirmedReversed());
		when(financialClient.registerRevenue(eq(AUTH), any(UUID.class), any(BigDecimal.class)))
				.thenReturn(RevenueResult.FAILED);
		when(stockClient.compensate(eq(AUTH), any(UUID.class))).thenReturn(CompensationResult.FAILED);

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		assertThat(ex.getSaleId()).isEqualTo(saleId);
		verify(recorder).updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO,
				SaleService.REASON_COMPENSATION_FAILED);
		verify(recorder, never()).updateStatus(eq(saleId), eq(SaleStatus.CANCELADA), any());
		verify(stockClient, times(1)).compensate(any(), any());
	}

	@Test
	void unconfirmedRevenueDoesNotCompensateOrComplete() {
		stockReturns(confirmedReversed());
		when(financialClient.registerRevenue(eq(AUTH), any(UUID.class), any(BigDecimal.class)))
				.thenReturn(RevenueResult.UNCONFIRMED);

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		verify(recorder).updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO,
				SaleService.REASON_REVENUE_UNCONFIRMED);
		verify(stockClient, never()).compensate(any(), any());
		verify(recorder, never()).updateStatus(eq(saleId), eq(SaleStatus.CONCLUIDA), any());
	}

	@Test
	void repeatedProductIsRejectedBeforeAnythingIsPersistedOrCalled() {
		CreateSaleRequest duplicated = new CreateSaleRequest(List.of(
				new CreateSaleRequest.Item(productA, new BigDecimal("1")),
				new CreateSaleRequest.Item(productA, new BigDecimal("2"))));

		assertThatThrownBy(() -> service.create(duplicated, AUTH, userId))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(ex.getCode()).isEqualTo("VALIDATION_ERROR");
				});
		verifyNoInteractions(recorder, stockClient, financialClient);
	}

	@Test
	void unexpectedPersistenceFailureAfterStockConfirmationReportsReconciliation() {
		stockReturns(confirmedReversed());
		doThrow(new IllegalStateException("banco indisponível")).when(recorder)
				.recordStockConfirmed(any(), any(), any());

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		assertThat(ex.getSaleId()).isEqualTo(saleId);
		verify(recorder).updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO, SaleService.REASON_INTERNAL_FAILURE);
		verifyNoInteractions(financialClient);
		verify(stockClient, never()).compensate(any(), any());
	}

	/** A: 2 x 2499999999.99 = 4999999999.98; B: 3 x priceB. Com 1666666666.67, o total é exatamente o máximo. */
	private StockReservationResult.Confirmed confirmedWithB(String priceB) {
		return new StockReservationResult.Confirmed(new StockContract.ReserveResponse(null, List.of(
				new StockContract.ReserveResponse.Item(productB, 3, new BigDecimal(priceB)),
				new StockContract.ReserveResponse.Item(productA, 2, new BigDecimal("2499999999.99")))));
	}

	@Test
	void totalExactlyAtTheLimitIsAccepted() {
		stockReturns(confirmedWithB("1666666666.67"));
		when(financialClient.registerRevenue(eq(AUTH), any(UUID.class), any(BigDecimal.class)))
				.thenReturn(RevenueResult.REGISTERED);

		SaleResponse response = service.create(request(), AUTH, userId);

		UUID saleId = savedSaleId();
		assertThat(response.estado()).isEqualTo(SaleStatus.CONCLUIDA);
		assertThat(response.valorTotal()).isEqualTo(new BigDecimal("9999999999.99"));
		verify(recorder).recordStockConfirmed(eq(saleId), any(), eq(new BigDecimal("9999999999.99")));
		verify(financialClient).registerRevenue(AUTH, saleId, new BigDecimal("9999999999.99"));
		verify(stockClient, never()).compensate(any(), any());
	}

	@Test
	void totalAboveTheLimitWithConfirmedCompensationCancelsWithoutPersistingPricesOrCallingFinancial() {
		// 4999999999.98 + 3 x 1666666666.68 = 10000000000.02
		stockReturns(confirmedWithB("1666666666.68"));
		when(stockClient.compensate(eq(AUTH), any(UUID.class))).thenReturn(CompensationResult.COMPENSATED);

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(ex.getCode()).isEqualTo("VALIDATION_ERROR");
		assertThat(ex.getSaleId()).isEqualTo(saleId);
		assertThat(ex.getEstado()).isEqualTo(SaleStatus.CANCELADA);
		verify(stockClient, times(1)).compensate(AUTH, saleId);
		verify(recorder).updateStatus(saleId, SaleStatus.CANCELADA, SaleService.REASON_TOTAL_LIMIT_EXCEEDED);
		verify(recorder, never()).recordStockConfirmed(any(), any(), any());
		verifyNoInteractions(financialClient);
	}

	@Test
	void totalAboveTheLimitWithUnconfirmedCompensationKeepsReconciliationAndNeverCancels() {
		stockReturns(confirmedWithB("1666666666.68"));
		when(stockClient.compensate(eq(AUTH), any(UUID.class))).thenReturn(CompensationResult.FAILED);

		ApiException ex = failure();

		UUID saleId = savedSaleId();
		assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		assertThat(ex.getSaleId()).isEqualTo(saleId);
		verify(stockClient, times(1)).compensate(AUTH, saleId);
		verify(recorder).updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO,
				SaleService.REASON_COMPENSATION_FAILED);
		verify(recorder, never()).updateStatus(eq(saleId), eq(SaleStatus.CANCELADA), any());
		verify(recorder, never()).recordStockConfirmed(any(), any(), any());
		verifyNoInteractions(financialClient);
	}

	@Test
	void maximumTotalMatchesNumeric12Dot2() {
		assertThat(SaleService.MAX_TOTAL).isEqualTo(new BigDecimal("9999999999.99"));
	}

}
