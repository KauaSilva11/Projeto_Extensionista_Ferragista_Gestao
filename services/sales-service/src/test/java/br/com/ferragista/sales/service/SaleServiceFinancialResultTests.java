package br.com.ferragista.sales.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import br.com.ferragista.sales.client.FinancialClient;
import br.com.ferragista.sales.client.StockClient;
import br.com.ferragista.sales.client.StockContract;
import br.com.ferragista.sales.client.StockReservationResult;
import br.com.ferragista.sales.dto.CreateSaleRequest;
import br.com.ferragista.sales.entity.SaleStatus;
import br.com.ferragista.sales.exception.ApiException;

/** Fluxo completo de Sales com o cliente financeiro real (HTTP simulado) para as respostas do Financial. */
class SaleServiceFinancialResultTests {

	private static final String AUTH = "Bearer token-original";
	private static final String REVENUES_URL = "http://financial/internal/financial/revenues";

	private final SaleRecorder recorder = mock(SaleRecorder.class);
	private final StockClient stockClient = mock(StockClient.class);
	private final RestClient.Builder financialBuilder = RestClient.builder().baseUrl("http://financial");
	private final MockRestServiceServer financialServer = MockRestServiceServer.bindTo(financialBuilder).build();
	private final SaleService service = new SaleService(recorder, stockClient,
			new FinancialClient(financialBuilder.build()));

	private final UUID userId = UUID.randomUUID();
	private final UUID productId = UUID.randomUUID();

	private void stockConfirms() {
		when(stockClient.reserve(eq(AUTH), any(UUID.class), anyList())).thenAnswer(invocation -> {
			UUID saleId = invocation.getArgument(1);
			return new StockReservationResult.Confirmed(new StockContract.ReserveResponse(saleId,
					List.of(new StockContract.ReserveResponse.Item(productId, 2, new BigDecimal("30.00")))));
		});
	}

	private ApiException createFailing() {
		Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(() -> service.create(
				new CreateSaleRequest(List.of(new CreateSaleRequest.Item(productId, new BigDecimal("2")))), AUTH,
				userId));
		assertThat(thrown).isInstanceOf(ApiException.class);
		return (ApiException) thrown;
	}

	@ParameterizedTest
	@ValueSource(ints = { 400, 401, 403, 404, 409, 422, 500, 502, 503, 504 })
	void anyFinancialErrorResponseKeepsReconciliationWithoutCompensation(int httpStatus) {
		stockConfirms();
		financialServer.expect(requestTo(REVENUES_URL)).andRespond(withStatus(HttpStatus.valueOf(httpStatus)));

		ApiException ex = createFailing();

		assertThat(ex.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		assertThat(ex.getSaleId()).isNotNull();
		verify(recorder).updateStatus(ex.getSaleId(), SaleStatus.PENDENTE_RECONCILIACAO,
				SaleService.REASON_REVENUE_UNCONFIRMED);
		verify(recorder, never()).updateStatus(any(), eq(SaleStatus.CANCELADA), any());
		verify(recorder, never()).updateStatus(any(), eq(SaleStatus.CONCLUIDA), any());
		verify(stockClient, never()).compensate(any(), any());
		financialServer.verify();
	}

	@Test
	void connectionRefusedBeforeAnyHttpCommunicationCompensatesAndCancelsOnlyAfterConfirmation() {
		stockConfirms();
		when(stockClient.compensate(eq(AUTH), any(UUID.class))).thenReturn(StockClient.CompensationResult.COMPENSATED);
		financialServer.expect(requestTo(REVENUES_URL)).andRespond(request -> {
			throw new ConnectException("Connection refused");
		});

		ApiException ex = createFailing();

		assertThat(ex.getEstado()).isEqualTo(SaleStatus.CANCELADA);
		verify(stockClient).compensate(eq(AUTH), eq(ex.getSaleId()));
		verify(recorder).updateStatus(ex.getSaleId(), SaleStatus.CANCELADA, SaleService.REASON_REVENUE_FAILED);
	}

	@Test
	void connectionRefusedWithUnconfirmedCompensationStaysInReconciliation() {
		stockConfirms();
		when(stockClient.compensate(eq(AUTH), any(UUID.class))).thenReturn(StockClient.CompensationResult.FAILED);
		financialServer.expect(requestTo(REVENUES_URL)).andRespond(request -> {
			throw new ConnectException("Connection refused");
		});

		ApiException ex = createFailing();

		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		verify(recorder, never()).updateStatus(any(), eq(SaleStatus.CANCELADA), any());
	}

	@Test
	void compensationIsNeverRequestedWithoutConfirmedStockWriteOff() {
		when(stockClient.reserve(eq(AUTH), any(UUID.class), anyList()))
				.thenReturn(new StockReservationResult.Unconfirmed(true, "timeout"));

		ApiException ex = createFailing();

		assertThat(ex.getEstado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		verify(stockClient, never()).compensate(any(), any());
		financialServer.verify();
	}
}
