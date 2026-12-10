package br.com.ferragista.sales.controller;

import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import br.com.ferragista.sales.TestTokens;
import br.com.ferragista.sales.config.JwtAuthenticationInterceptor;
import br.com.ferragista.sales.dto.PageResponse;
import br.com.ferragista.sales.dto.SaleDetailResponse;
import br.com.ferragista.sales.entity.SaleStatus;
import br.com.ferragista.sales.exception.ApiException;
import br.com.ferragista.sales.exception.GlobalExceptionHandler;
import br.com.ferragista.sales.service.JwtService;
import br.com.ferragista.sales.service.SaleQueryService;
import br.com.ferragista.sales.service.SaleService;

class SaleQueryControllerTests {

	private final SaleQueryService queryService = mock(SaleQueryService.class);

	private final MockMvc mockMvc = MockMvcBuilders
			.standaloneSetup(new SaleController(mock(SaleService.class), queryService))
			.addInterceptors(new JwtAuthenticationInterceptor(new JwtService(TestTokens.SECRET)))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();

	private final UUID saleId = UUID.randomUUID();
	private final UUID productId = UUID.randomUUID();

	private String bearer(String role) {
		return "Bearer " + TestTokens.valid(role);
	}

	private SaleDetailResponse confirmedSale() {
		return new SaleDetailResponse(saleId, SaleStatus.CONCLUIDA,
				Instant.parse("2026-12-06T22:00:00Z").atOffset(ZoneOffset.UTC),
				List.of(new SaleDetailResponse.Item(productId, 2, new BigDecimal("30.00"))), new BigDecimal("60.00"));
	}

	@Test
	void queriesRequireAuthentication() throws Exception {
		mockMvc.perform(get("/api/v1/sales")).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		mockMvc.perform(get("/api/v1/sales/" + saleId)).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/sales/" + saleId).header(HttpHeaders.AUTHORIZATION, "Bearer lixo"))
				.andExpect(status().isUnauthorized());
		verifyNoInteractions(queryService);
	}

	@ParameterizedTest
	@ValueSource(strings = { "PROPRIETARIO", "FUNCIONARIO" })
	void bothRolesCanQuery(String role) throws Exception {
		when(queryService.get(saleId)).thenReturn(confirmedSale());
		when(queryService.list(0, 20)).thenReturn(new PageResponse<>(List.of(confirmedSale()), 0, 20, 1, 1));

		mockMvc.perform(get("/api/v1/sales/" + saleId).header(HttpHeaders.AUTHORIZATION, bearer(role)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, bearer(role)))
				.andExpect(status().isOk());
	}

	@Test
	void getByIdReturnsSaleWithUtcTimestampAndHistoricalPrices() throws Exception {
		when(queryService.get(saleId)).thenReturn(confirmedSale());

		mockMvc.perform(get("/api/v1/sales/" + saleId).header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.estado").value("CONCLUIDA"))
				.andExpect(jsonPath("$.createdAt", matchesPattern("2026-12-06T22:00(:00)?(\\.0+)?Z")))
				.andExpect(jsonPath("$.itens[0].produtoId").value(productId.toString()))
				.andExpect(jsonPath("$.itens[0].quantidade").value(2))
				.andExpect(jsonPath("$.itens[0].precoUnitario").value(30.00))
				.andExpect(jsonPath("$.valorTotal").value(60.00));
	}

	@Test
	void saleWithoutConfirmedStockReturnsExplicitNullPricesAndTotal() throws Exception {
		when(queryService.get(saleId)).thenReturn(new SaleDetailResponse(saleId, SaleStatus.PENDENTE_RECONCILIACAO,
				OffsetDateTime.parse("2026-12-06T22:00:00Z"),
				List.of(new SaleDetailResponse.Item(productId, 2, null)), null));

		mockMvc.perform(get("/api/v1/sales/" + saleId).header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PENDENTE_RECONCILIACAO"))
				.andExpect(jsonPath("$.itens[0].precoUnitario", nullValue()))
				.andExpect(jsonPath("$.valorTotal", nullValue()));
	}

	@Test
	void unknownSaleReturns404InCommonFormat() throws Exception {
		when(queryService.get(saleId)).thenThrow(
				new ApiException(HttpStatus.NOT_FOUND, "SALE_NOT_FOUND", "Venda não encontrada."));

		mockMvc.perform(get("/api/v1/sales/" + saleId).header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO")))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.code").value("SALE_NOT_FOUND"))
				.andExpect(jsonPath("$.path").value("/api/v1/sales/" + saleId))
				.andExpect(jsonPath("$.timestamp").exists());
	}

	@Test
	void malformedSaleIdReturns400() throws Exception {
		mockMvc.perform(get("/api/v1/sales/nao-e-uuid").header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		verifyNoInteractions(queryService);
	}

	@Test
	void listUsesDefaultsAndReturnsPageEnvelope() throws Exception {
		when(queryService.list(0, 20)).thenReturn(new PageResponse<>(List.of(confirmedSale()), 0, 20, 1, 1));

		mockMvc.perform(get("/api/v1/sales").header(HttpHeaders.AUTHORIZATION, bearer("PROPRIETARIO")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.totalPages").value(1));
		verify(queryService).list(0, 20);
	}

	@Test
	void listPassesExplicitPageAndSize() throws Exception {
		when(queryService.list(eq(3), eq(50))).thenReturn(new PageResponse<>(List.of(), 3, 50, 120, 3));

		mockMvc.perform(get("/api/v1/sales?page=3&size=50").header(HttpHeaders.AUTHORIZATION, bearer("PROPRIETARIO")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page").value(3))
				.andExpect(jsonPath("$.size").value(50))
				.andExpect(jsonPath("$.totalPages").value(3));
		verify(queryService).list(3, 50);
	}

	@ParameterizedTest
	@ValueSource(strings = { "page=abc", "size=abc", "page=1.5", "page=99999999999" })
	void nonNumericParametersReturn400(String query) throws Exception {
		mockMvc.perform(get("/api/v1/sales?" + query).header(HttpHeaders.AUTHORIZATION, bearer("PROPRIETARIO")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		verifyNoInteractions(queryService);
	}

	@Test
	void outOfRangeParametersRejectedByServiceReturn400() throws Exception {
		when(queryService.list(anyInt(), eq(101))).thenThrow(new ApiException(HttpStatus.BAD_REQUEST,
				"VALIDATION_ERROR", "size: deve estar entre 1 e 100"));
		when(queryService.list(eq(-1), anyInt())).thenThrow(new ApiException(HttpStatus.BAD_REQUEST,
				"VALIDATION_ERROR", "page: deve ser maior ou igual a 0"));

		mockMvc.perform(get("/api/v1/sales?size=101").header(HttpHeaders.AUTHORIZATION, bearer("PROPRIETARIO")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		mockMvc.perform(get("/api/v1/sales?page=-1").header(HttpHeaders.AUTHORIZATION, bearer("PROPRIETARIO")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}
}
