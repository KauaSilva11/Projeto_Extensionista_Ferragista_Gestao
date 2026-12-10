package br.com.ferragista.financial.controller;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import br.com.ferragista.financial.InMemoryRevenues;
import br.com.ferragista.financial.TestTokens;
import br.com.ferragista.financial.config.JwtAuthenticationInterceptor;
import br.com.ferragista.financial.exception.GlobalExceptionHandler;
import br.com.ferragista.financial.repository.RevenueRepository;
import br.com.ferragista.financial.service.JwtService;
import br.com.ferragista.financial.service.RevenueService;

class InternalRevenueControllerTests {

	private static final String URL = "/internal/financial/revenues";

	private final RevenueRepository repository = InMemoryRevenues.repository();

	private final MockMvc mockMvc = MockMvcBuilders
			.standaloneSetup(new InternalRevenueController(new RevenueService(repository)))
			.addInterceptors(new JwtAuthenticationInterceptor(new JwtService(TestTokens.SECRET)))
			.setControllerAdvice(new GlobalExceptionHandler())
			.build();

	private final UUID saleId = UUID.randomUUID();

	private String bearer(String role) {
		return "Bearer " + TestTokens.valid(role);
	}

	private ResultActions send(String role, String json) throws Exception {
		return mockMvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, bearer(role))
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private String body(String valorTotal) {
		return "{\"saleId\":\"" + saleId + "\",\"valorTotal\":" + valorTotal + "}";
	}

	@Test
	void withoutTokenReturns401InCommonFormat() throws Exception {
		mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body("60.00")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
				.andExpect(jsonPath("$.message").exists())
				.andExpect(jsonPath("$.path").value(URL))
				.andExpect(jsonPath("$.timestamp").exists());
	}

	@Test
	void invalidExpiredOrWronglySignedTokenReturns401() throws Exception {
		for (String authorization : new String[] { "Bearer abc", "Basic abc",
				"Bearer " + TestTokens.token(TestTokens.SECRET, "FUNCIONARIO", Instant.now().minusSeconds(5)),
				"Bearer " + TestTokens.token("ffffffffffffffffffffffffffffffff", "FUNCIONARIO",
						Instant.now().plusSeconds(60)) }) {
			mockMvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, authorization)
					.contentType(MediaType.APPLICATION_JSON).content(body("60.00")))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		}
		org.assertj.core.api.Assertions.assertThat(repository.findById(saleId)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "PROPRIETARIO", "FUNCIONARIO" })
	void bothRolesCanRegisterRevenue(String role) throws Exception {
		UUID otherSale = UUID.randomUUID();
		mockMvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, bearer(role))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"saleId\":\"" + otherSale + "\",\"valorTotal\":10.50}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.saleId").value(otherSale.toString()));
	}

	@Test
	void firstWriteReturns201WithUtcTimestamp() throws Exception {
		send("FUNCIONARIO", body("60")).andExpect(status().isCreated())
				.andExpect(jsonPath("$.saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.valorTotal").value(60.00))
				.andExpect(jsonPath("$.createdAt", matchesPattern(".*Z$")));
	}

	@Test
	void repeatedRequestReturns200WithTheExistingRevenue() throws Exception {
		String first = send("FUNCIONARIO", body("60.00")).andExpect(status().isCreated()).andReturn().getResponse()
				.getContentAsString();

		send("PROPRIETARIO", body("60")).andExpect(status().isOk()).andExpect(content().json(first));
	}

	@Test
	void differentValueReturns409AndKeepsTheOriginalRevenue() throws Exception {
		String first = send("FUNCIONARIO", body("60.00")).andExpect(status().isCreated()).andReturn().getResponse()
				.getContentAsString();

		send("FUNCIONARIO", body("61.00")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.code").value("SALE_ID_CONFLICT"))
				.andExpect(jsonPath("$.message").exists())
				.andExpect(jsonPath("$.path").value(URL))
				.andExpect(jsonPath("$.timestamp").exists());

		send("FUNCIONARIO", body("60.00")).andExpect(status().isOk()).andExpect(content().json(first));
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "0.00", "-1", "60.001", "0.005", "12345678901.00", "\"abc\"", "null", "true",
			"[]" })
	void invalidValueReturns400(String valorTotal) throws Exception {
		send("FUNCIONARIO", body(valorTotal)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.path").value(URL));
		org.assertj.core.api.Assertions.assertThat(repository.findById(saleId)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{}",
			"{\"valorTotal\":60.00}",
			"{\"saleId\":null,\"valorTotal\":60.00}",
			"{\"saleId\":\"nao-e-uuid\",\"valorTotal\":60.00}",
			"{\"saleId\":\"00000000-0000-0000-0000-000000000001\"}",
			"nÃ£o Ã© json",
			"" })
	void invalidBodyReturns400(String json) throws Exception {
		send("FUNCIONARIO", json).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void unexpectedFailureReturns500WithoutInternals() throws Exception {
		RevenueRepository failing = org.mockito.Mockito.mock(RevenueRepository.class);
		org.mockito.Mockito.when(failing.insertIfAbsent(org.mockito.ArgumentMatchers.any(),
				org.mockito.ArgumentMatchers.any())).thenThrow(new IllegalStateException("detalhe interno"));
		MockMvc failingMvc = MockMvcBuilders
				.standaloneSetup(new InternalRevenueController(new RevenueService(failing)))
				.addInterceptors(new JwtAuthenticationInterceptor(new JwtService(TestTokens.SECRET)))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();

		failingMvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, bearer("FUNCIONARIO"))
				.contentType(MediaType.APPLICATION_JSON).content(body("60.00")))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.status").value(500))
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andExpect(jsonPath("$.message").value("Erro inesperado."))
				.andExpect(jsonPath("$.path").value(URL));
	}
}
