package br.com.ferragista.sales.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import br.com.ferragista.sales.client.FinancialClient.RevenueResult;
import br.com.ferragista.sales.client.StockClient.CompensationResult;
import br.com.ferragista.sales.dto.RequestedItem;
import br.com.ferragista.sales.exception.StockShortage;

class InternalClientsTests {

	private static final String AUTH = "Bearer token-original";

	private final UUID saleId = UUID.randomUUID();
	private final UUID productId = UUID.randomUUID();
	private final List<RequestedItem> items = List.of(new RequestedItem(productId, 2));

	private final RestClient.Builder stockBuilder = RestClient.builder().baseUrl("http://stock");
	private final MockRestServiceServer stockServer = MockRestServiceServer.bindTo(stockBuilder).build();
	private final StockClient stockClient = new StockClient(stockBuilder.build());

	private final RestClient.Builder financialBuilder = RestClient.builder().baseUrl("http://financial");
	private final MockRestServiceServer financialServer = MockRestServiceServer.bindTo(financialBuilder).build();
	private final FinancialClient financialClient = new FinancialClient(financialBuilder.build());

	private void stockAnswers(HttpStatus status, String body) {
		stockServer.expect(requestTo("http://stock/internal/stock/sales"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Authorization", AUTH))
				.andExpect(jsonPath("$.saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.itens[0].produtoId").value(productId.toString()))
				.andExpect(jsonPath("$.itens[0].quantidade").value(2))
				.andExpect(jsonPath("$.itens[0].precoUnitario").doesNotExist())
				.andRespond(withStatus(status).contentType(MediaType.APPLICATION_JSON).body(body));
	}

	@Test
	void reserveSendsSaleIdAndItemsWithoutPricesAndForwardsAuthorization() {
		stockAnswers(HttpStatus.OK, "{\"saleId\":\"" + saleId + "\",\"itens\":[{\"produtoId\":\"" + productId
				+ "\",\"quantidade\":2,\"precoUnitario\":30.00}]}");

		StockReservationResult result = stockClient.reserve(AUTH, saleId, items);

		assertThat(result).isInstanceOfSatisfying(StockReservationResult.Confirmed.class, confirmed -> {
			assertThat(confirmed.response().saleId()).isEqualTo(saleId);
			assertThat(confirmed.response().itens()).singleElement().satisfies(item -> {
				assertThat(item.produtoId()).isEqualTo(productId);
				assertThat(item.quantidade()).isEqualTo(2);
				assertThat(item.precoUnitario()).isEqualByComparingTo(new BigDecimal("30.00"));
			});
		});
		stockServer.verify();
	}

	@Test
	void insufficientStockIsClassifiedWithDetails() {
		stockAnswers(HttpStatus.CONFLICT, "{\"timestamp\":\"2026-12-01T18:30:00Z\",\"status\":409,"
				+ "\"code\":\"INSUFFICIENT_STOCK\",\"message\":\"x\",\"path\":\"/internal/stock/sales\","
				+ "\"saleId\":\"" + saleId + "\",\"detalhes\":[{\"produtoId\":\"" + productId
				+ "\",\"quantidadeSolicitada\":2,\"quantidadeDisponivel\":1}]}");

		StockReservationResult result = stockClient.reserve(AUTH, saleId, items);

		assertThat(result).isEqualTo(new StockReservationResult.InsufficientStock(
				List.of(new StockShortage(productId, 2, 1))));
	}

	@Test
	void productNotFoundIsClassified() {
		stockAnswers(HttpStatus.NOT_FOUND, "{\"status\":404,\"code\":\"PRODUCT_NOT_FOUND\",\"message\":\"x\"}");

		assertThat(stockClient.reserve(AUTH, saleId, items)).isInstanceOf(StockReservationResult.ProductNotFound.class);
	}

	@Test
	void concurrentOperationAndServerErrorsAreRetryable() {
		stockAnswers(HttpStatus.CONFLICT, "{\"status\":409,\"code\":\"CONCURRENT_OPERATION\"}");
		assertThat(stockClient.reserve(AUTH, saleId, items))
				.isInstanceOfSatisfying(StockReservationResult.Unconfirmed.class,
						unconfirmed -> assertThat(unconfirmed.retryable()).isTrue());

		stockServer.reset();
		stockAnswers(HttpStatus.INTERNAL_SERVER_ERROR, "{\"status\":500,\"code\":\"INTERNAL_ERROR\"}");
		assertThat(stockClient.reserve(AUTH, saleId, items))
				.isInstanceOfSatisfying(StockReservationResult.Unconfirmed.class,
						unconfirmed -> assertThat(unconfirmed.retryable()).isTrue());

		stockServer.reset();
		stockAnswers(HttpStatus.BAD_GATEWAY, "bad gateway sem json");
		assertThat(stockClient.reserve(AUTH, saleId, items))
				.isInstanceOfSatisfying(StockReservationResult.Unconfirmed.class,
						unconfirmed -> assertThat(unconfirmed.retryable()).isTrue());
	}

	@Test
	void otherClientErrorsAreNotRetryable() {
		stockAnswers(HttpStatus.CONFLICT, "{\"status\":409,\"code\":\"SALE_ID_CONFLICT\"}");
		assertThat(stockClient.reserve(AUTH, saleId, items))
				.isInstanceOfSatisfying(StockReservationResult.Unconfirmed.class,
						unconfirmed -> assertThat(unconfirmed.retryable()).isFalse());

		stockServer.reset();
		stockAnswers(HttpStatus.UNAUTHORIZED, "{\"status\":401,\"code\":\"UNAUTHORIZED\"}");
		assertThat(stockClient.reserve(AUTH, saleId, items))
				.isInstanceOfSatisfying(StockReservationResult.Unconfirmed.class,
						unconfirmed -> assertThat(unconfirmed.retryable()).isFalse());
	}

	@Test
	void timeoutIsRetryableAndUnparseableSuccessBodyIsUnconfirmed() {
		stockServer.expect(requestTo("http://stock/internal/stock/sales"))
				.andRespond(request -> {
					throw new SocketTimeoutException("read timed out");
				});
		assertThat(stockClient.reserve(AUTH, saleId, items))
				.isInstanceOfSatisfying(StockReservationResult.Unconfirmed.class,
						unconfirmed -> assertThat(unconfirmed.retryable()).isTrue());

		stockServer.reset();
		stockAnswers(HttpStatus.OK, "isto não é json");
		assertThat(stockClient.reserve(AUTH, saleId, items))
				.isInstanceOfSatisfying(StockReservationResult.Unconfirmed.class,
						unconfirmed -> assertThat(unconfirmed.retryable()).isTrue());
	}

	@Test
	void compensationPostsWithoutBodyAndNeedsCompensadoState() {
		stockServer.expect(requestTo("http://stock/internal/stock/sales/" + saleId + "/compensation"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Authorization", AUTH))
				.andExpect(content().string(""))
				.andRespond(withSuccess("{\"saleId\":\"" + saleId + "\",\"estado\":\"COMPENSADO\"}",
						MediaType.APPLICATION_JSON));

		assertThat(stockClient.compensate(AUTH, saleId)).isEqualTo(CompensationResult.COMPENSATED);
		stockServer.verify();
	}

	@Test
	void compensationFailsOnErrorStatusUnexpectedBodyOrTimeout() {
		String url = "http://stock/internal/stock/sales/" + saleId + "/compensation";

		stockServer.expect(requestTo(url)).andRespond(withStatus(HttpStatus.NOT_FOUND)
				.contentType(MediaType.APPLICATION_JSON).body("{\"code\":\"SALE_STOCK_NOT_FOUND\"}"));
		assertThat(stockClient.compensate(AUTH, saleId)).isEqualTo(CompensationResult.FAILED);

		stockServer.reset();
		stockServer.expect(requestTo(url)).andRespond(withSuccess("{\"saleId\":\"" + saleId
				+ "\",\"estado\":\"OUTRO\"}", MediaType.APPLICATION_JSON));
		assertThat(stockClient.compensate(AUTH, saleId)).isEqualTo(CompensationResult.FAILED);

		stockServer.reset();
		stockServer.expect(requestTo(url)).andRespond(request -> {
			throw new SocketTimeoutException("read timed out");
		});
		assertThat(stockClient.compensate(AUTH, saleId)).isEqualTo(CompensationResult.FAILED);
	}

	@Test
	void revenueSendsSaleIdAndTotalAndForwardsAuthorization() {
		financialServer.expect(requestTo("http://financial/internal/financial/revenues"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Authorization", AUTH))
				.andExpect(jsonPath("$.saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.valorTotal").value(60.00))
				.andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("{}"));

		assertThat(financialClient.registerRevenue(AUTH, saleId, new BigDecimal("60.00")))
				.isEqualTo(RevenueResult.REGISTERED);
		financialServer.verify();
	}

	@Test
	void revenueAnyErrorResponseIsUnconfirmed() {
		String url = "http://financial/internal/financial/revenues";
		for (HttpStatus status : List.of(HttpStatus.BAD_REQUEST, HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN,
				HttpStatus.NOT_FOUND, HttpStatus.CONFLICT, HttpStatus.UNPROCESSABLE_ENTITY,
				HttpStatus.INTERNAL_SERVER_ERROR, HttpStatus.BAD_GATEWAY, HttpStatus.SERVICE_UNAVAILABLE,
				HttpStatus.GATEWAY_TIMEOUT)) {
			financialServer.reset();
			financialServer.expect(requestTo(url)).andRespond(withStatus(status));
			assertThat(financialClient.registerRevenue(AUTH, saleId, BigDecimal.TEN))
					.as(status.toString()).isEqualTo(RevenueResult.UNCONFIRMED);
		}
	}

	@Test
	void revenueTimeoutIsUnconfirmed() {
		String url = "http://financial/internal/financial/revenues";

		financialServer.expect(requestTo(url)).andRespond(request -> {
			throw new SocketTimeoutException("read timed out");
		});
		assertThat(financialClient.registerRevenue(AUTH, saleId, BigDecimal.TEN)).isEqualTo(RevenueResult.UNCONFIRMED);
	}

	@Test
	void revenueConnectionRefusedIsFailureBecauseNothingWasSent() {
		financialServer.expect(requestTo("http://financial/internal/financial/revenues")).andRespond(request -> {
			throw new ConnectException("Connection refused");
		});

		assertThat(financialClient.registerRevenue(AUTH, saleId, BigDecimal.TEN)).isEqualTo(RevenueResult.FAILED);
	}

	@Test
	void genericIoErrorInRevenueIsUnconfirmed() {
		financialServer.expect(requestTo("http://financial/internal/financial/revenues")).andRespond(request -> {
			throw new IOException("connection reset");
		});

		assertThat(financialClient.registerRevenue(AUTH, saleId, BigDecimal.TEN)).isEqualTo(RevenueResult.UNCONFIRMED);
	}
}
