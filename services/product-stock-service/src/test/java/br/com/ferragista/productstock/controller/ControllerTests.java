package br.com.ferragista.productstock.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import br.com.ferragista.productstock.TestTokens;
import br.com.ferragista.productstock.config.JwtAuthenticationInterceptor;
import br.com.ferragista.productstock.dto.ProductResponse;
import br.com.ferragista.productstock.dto.SaleStockRequest;
import br.com.ferragista.productstock.exception.ApiException;
import br.com.ferragista.productstock.exception.GlobalExceptionHandler;
import br.com.ferragista.productstock.exception.StockShortage;
import br.com.ferragista.productstock.service.JwtService;
import br.com.ferragista.productstock.service.ProductService;
import br.com.ferragista.productstock.service.SaleStockService;
import br.com.ferragista.productstock.service.StockService;

class ControllerTests {

	private final ProductService productService = mock(ProductService.class);
	private final StockService stockService = mock(StockService.class);
	private final SaleStockService saleStockService = mock(SaleStockService.class);

	private final MockMvc mockMvc = MockMvcBuilders
			.standaloneSetup(new ProductController(productService), new StockController(stockService),
					new InternalStockController(saleStockService))
			.addInterceptors(new JwtAuthenticationInterceptor(new JwtService(TestTokens.SECRET)))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();

	private String bearer(String role) {
		return "Bearer " + TestTokens.valid(role);
	}

	@Test
	void requestWithoutTokenReturns401InDocumentedFormat() throws Exception {
		mockMvc.perform(get("/api/v1/products"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
				.andExpect(jsonPath("$.path").value("/api/v1/products"))
				.andExpect(jsonPath("$.timestamp").exists())
				.andExpect(jsonPath("$.saleId").doesNotExist())
				.andExpect(jsonPath("$.detalhes").doesNotExist());
	}

	@Test
	void invalidTokenReturns401() throws Exception {
		mockMvc.perform(get("/api/v1/stock").header(HttpHeaders.AUTHORIZATION, "Bearer lixo"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void internalRoutesRequireTokenToo() throws Exception {
		mockMvc.perform(post("/internal/stock/sales/" + UUID.randomUUID() + "/compensation"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void bothRolesCanListProducts() throws Exception {
		when(productService.list()).thenReturn(List.of());

		for (String role : List.of("PROPRIETARIO", "FUNCIONARIO")) {
			mockMvc.perform(get("/api/v1/products").header(HttpHeaders.AUTHORIZATION, bearer(role)))
					.andExpect(status().isOk());
		}
	}

	@Test
	void createProductReturns201() throws Exception {
		UUID id = UUID.randomUUID();
		when(productService.create(any())).thenReturn(
				new ProductResponse(id, "Martelo", new BigDecimal("30.00"), 5, null, null));

		mockMvc.perform(post("/api/v1/products")
				.header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Martelo\",\"price\":30.00,\"quantity\":5}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(id.toString()))
				.andExpect(jsonPath("$.quantity").value(5));
	}

	@Test
	void invalidProductReturnsValidationError() throws Exception {
		mockMvc.perform(post("/api/v1/products")
				.header(HttpHeaders.AUTHORIZATION, bearer("PROPRIETARIO"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\" \",\"price\":0,\"quantity\":-1}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void priceWithMoreThanTwoDecimalsIsRejected() throws Exception {
		mockMvc.perform(put("/api/v1/products/" + UUID.randomUUID())
				.header(HttpHeaders.AUTHORIZATION, bearer("PROPRIETARIO"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Martelo\",\"price\":1.999}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void malformedIdReturns400() throws Exception {
		mockMvc.perform(get("/api/v1/products/nao-e-uuid").header(HttpHeaders.AUTHORIZATION, bearer("PROPRIETARIO")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void negativeStockQuantityReturns400() throws Exception {
		mockMvc.perform(put("/api/v1/stock/" + UUID.randomUUID())
				.header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"quantity\":-1}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void insufficientStockReturns409WithSaleIdAndDetails() throws Exception {
		UUID saleId = UUID.randomUUID();
		UUID productId = UUID.randomUUID();
		when(saleStockService.reserve(any(SaleStockRequest.class))).thenThrow(new ApiException(HttpStatus.CONFLICT,
				"INSUFFICIENT_STOCK", "Não há estoque suficiente para concluir a venda.", saleId,
				List.of(new StockShortage(productId, 2, 1))));

		mockMvc.perform(post("/internal/stock/sales")
				.header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"saleId\":\"" + saleId + "\",\"itens\":[{\"produtoId\":\"" + productId
						+ "\",\"quantidade\":2}]}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
				.andExpect(jsonPath("$.saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.detalhes[0].produtoId").value(productId.toString()))
				.andExpect(jsonPath("$.detalhes[0].quantidadeSolicitada").value(2))
				.andExpect(jsonPath("$.detalhes[0].quantidadeDisponivel").value(1));
	}

	@Test
	void saleRequestWithEmptyItemsOrZeroQuantityReturns400() throws Exception {
		mockMvc.perform(post("/internal/stock/sales")
				.header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"saleId\":\"" + UUID.randomUUID() + "\",\"itens\":[]}"))
				.andExpect(status().isBadRequest());
		mockMvc.perform(post("/internal/stock/sales")
				.header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"saleId\":\"" + UUID.randomUUID() + "\",\"itens\":[{\"produtoId\":\""
						+ UUID.randomUUID() + "\",\"quantidade\":0}]}"))
				.andExpect(status().isBadRequest());
	}
}
