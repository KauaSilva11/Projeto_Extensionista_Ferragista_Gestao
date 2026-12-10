package br.com.ferragista.sales.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import br.com.ferragista.sales.TestTokens;
import br.com.ferragista.sales.config.JwtAuthenticationInterceptor;
import br.com.ferragista.sales.dto.CreateSaleRequest;
import br.com.ferragista.sales.dto.SaleResponse;
import br.com.ferragista.sales.entity.SaleStatus;
import br.com.ferragista.sales.exception.ApiException;
import br.com.ferragista.sales.exception.GlobalExceptionHandler;
import br.com.ferragista.sales.exception.StockShortage;
import br.com.ferragista.sales.service.JwtService;
import br.com.ferragista.sales.service.SaleQueryService;
import br.com.ferragista.sales.service.SaleService;

class SaleControllerTests {

	private final SaleService saleService = mock(SaleService.class);
	private final SaleQueryService saleQueryService = mock(SaleQueryService.class);

	private final MockMvc mockMvc = MockMvcBuilders
			.standaloneSetup(new SaleController(saleService, saleQueryService))
			.addInterceptors(new JwtAuthenticationInterceptor(new JwtService(TestTokens.SECRET)))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();

	private final UUID productId = UUID.randomUUID();

	private String bearer(String role) {
		return "Bearer " + TestTokens.valid(role);
	}

	private String body(String quantidade) {
		return "{\"itens\":[{\"produtoId\":\"" + productId + "\",\"quantidade\":" + quantidade + "}]}";
	}

	@Test
	void withoutTokenReturns401InCommonFormat() throws Exception {
		mockMvc.perform(post("/api/v1/sales").contentType(MediaType.APPLICATION_JSON).content(body("1")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
				.andExpect(jsonPath("$.path").value("/api/v1/sales"))
				.andExpect(jsonPath("$.timestamp").exists());
		verifyNoInteractions(saleService);
	}

	@Test
	void invalidOrExpiredTokenReturns401() throws Exception {
		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, "Bearer abc")
				.contentType(MediaType.APPLICATION_JSON).content(body("1")))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION,
				"Bearer " + TestTokens.token("ffffffffffffffffffffffffffffffff", "FUNCIONARIO",
						java.time.Instant.now().plusSeconds(60)))
				.contentType(MediaType.APPLICATION_JSON).content(body("1")))
				.andExpect(status().isUnauthorized());
		verifyNoInteractions(saleService);
	}

	@Test
	void createsSaleForBothRolesForwardingOriginalAuthorizationHeader() throws Exception {
		UUID saleId = UUID.randomUUID();
		when(saleService.create(any(CreateSaleRequest.class), any(String.class), any(UUID.class)))
				.thenReturn(new SaleResponse(saleId, SaleStatus.CONCLUIDA,
						List.of(new SaleResponse.Item(productId, 2, new BigDecimal("30.00"))),
						new BigDecimal("60.00")));
		String authorization = bearer("FUNCIONARIO");

		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, authorization)
				.contentType(MediaType.APPLICATION_JSON).content(body("2")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.estado").value("CONCLUIDA"))
				.andExpect(jsonPath("$.itens[0].produtoId").value(productId.toString()))
				.andExpect(jsonPath("$.itens[0].quantidade").value(2))
				.andExpect(jsonPath("$.itens[0].precoUnitario").value(30.00))
				.andExpect(jsonPath("$.valorTotal").value(60.00));

		verify(saleService).create(any(CreateSaleRequest.class), eq(authorization), any(UUID.class));

		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, bearer("PROPRIETARIO"))
				.contentType(MediaType.APPLICATION_JSON).content(body("2")))
				.andExpect(status().isCreated());
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "-1", "1.5", "2.0", "\"abc\"", "null", "true", "1000000000" })
	void invalidQuantityReturns400(String quantidade) throws Exception {
		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON).content(body(quantidade)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.status").value(400));
		verifyNoInteractions(saleService);
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{}",
			"{\"itens\":null}",
			"{\"itens\":[]}",
			"{\"itens\":[null]}",
			"{\"itens\":[{\"quantidade\":1}]}",
			"{\"itens\":[{\"produtoId\":\"nao-e-uuid\",\"quantidade\":1}]}",
			"{\"itens\":[{\"produtoId\":null,\"quantidade\":1}]}",
			"{\"itens\":[{\"produtoId\":\"00000000-0000-0000-0000-000000000001\"}]}",
			"{\"itens\":\"x\"}",
			"não é json",
			"" })
	void invalidBodyReturns400(String json) throws Exception {
		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON).content(json))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		verifyNoInteractions(saleService);
	}

	@Test
	void clientProvidedPriceIsIgnored() throws Exception {
		when(saleService.create(any(CreateSaleRequest.class), any(String.class), any(UUID.class)))
				.thenReturn(new SaleResponse(UUID.randomUUID(), SaleStatus.CONCLUIDA, List.of(), BigDecimal.ONE));

		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"itens\":[{\"produtoId\":\"" + productId + "\",\"quantidade\":1,\"preco\":0.01}]}"))
				.andExpect(status().isCreated());
	}

	@Test
	void insufficientStockReturns409WithSaleIdAndDetails() throws Exception {
		UUID saleId = UUID.randomUUID();
		when(saleService.create(any(CreateSaleRequest.class), any(String.class), any(UUID.class)))
				.thenThrow(new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
						"Não há estoque suficiente para concluir a venda.", saleId, null,
						List.of(new StockShortage(productId, 2, 1))));

		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON).content(body("2")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
				.andExpect(jsonPath("$.saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.estado").doesNotExist())
				.andExpect(jsonPath("$.detalhes[0].produtoId").value(productId.toString()))
				.andExpect(jsonPath("$.detalhes[0].quantidadeSolicitada").value(2))
				.andExpect(jsonPath("$.detalhes[0].quantidadeDisponivel").value(1));
	}

	@Test
	void pendingReconciliationReturns503WithSaleIdAndState() throws Exception {
		UUID saleId = UUID.randomUUID();
		when(saleService.create(any(CreateSaleRequest.class), any(String.class), any(UUID.class)))
				.thenThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STOCK_RESULT_UNCONFIRMED", "msg",
						saleId, SaleStatus.PENDENTE_RECONCILIACAO, null));

		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON).content(body("2")))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.estado").value("PENDENTE_RECONCILIACAO"))
				.andExpect(jsonPath("$.detalhes").doesNotExist());
	}

	@Test
	void unexpectedErrorReturns500WithoutInternals() throws Exception {
		when(saleService.create(any(CreateSaleRequest.class), any(String.class), any(UUID.class)))
				.thenThrow(new IllegalStateException("detalhe interno"));

		mockMvc.perform(post("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON).content(body("2")))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andExpect(jsonPath("$.message").value("Erro inesperado."));
	}
}
