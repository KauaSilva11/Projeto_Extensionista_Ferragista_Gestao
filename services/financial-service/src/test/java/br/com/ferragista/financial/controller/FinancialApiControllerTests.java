package br.com.ferragista.financial.controller;

import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import br.com.ferragista.financial.InMemoryLedger;
import br.com.ferragista.financial.TestTokens;
import br.com.ferragista.financial.config.JwtAuthenticationInterceptor;
import br.com.ferragista.financial.config.OwnerOnlyInterceptor;
import br.com.ferragista.financial.exception.GlobalExceptionHandler;
import br.com.ferragista.financial.service.ExpenseService;
import br.com.ferragista.financial.service.FinancialReportService;
import br.com.ferragista.financial.service.JwtService;
import br.com.ferragista.financial.service.RevenueCatalogService;

/** Rotas públicas da seção 18 com serviços reais sobre repositórios em memória. */
class FinancialApiControllerTests {

	private static final String REVENUES = "/api/v1/financial/revenues";
	private static final String EXPENSES = "/api/v1/financial/expenses";
	private static final String CASH_FLOW = "/api/v1/financial/cash-flow";
	private static final String REPORTS = "/api/v1/financial/reports";

	private final InMemoryLedger ledger = new InMemoryLedger();

	private final MockMvc mockMvc = buildMvc(ledger);

	private static MockMvc buildMvc(InMemoryLedger ledger) {
		RevenueCatalogService revenues = new RevenueCatalogService(ledger.manualRepository, ledger.saleRepository);
		ExpenseService expenses = new ExpenseService(ledger.expenseRepository);
		FinancialReportService reports = new FinancialReportService(ledger.manualRepository, ledger.saleRepository,
				ledger.expenseRepository);
		return MockMvcBuilders
				.standaloneSetup(new RevenueController(revenues), new ExpenseController(expenses),
						new FinancialReportController(reports))
				.addInterceptors(new JwtAuthenticationInterceptor(new JwtService(TestTokens.SECRET)))
				.addMappedInterceptors(new String[] { CASH_FLOW, REPORTS }, new OwnerOnlyInterceptor())
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	private static String bearer(String role) {
		return "Bearer " + TestTokens.valid(role);
	}

	private static String entry(String valor) {
		return "{\"descricao\":\"Corte de chaves\",\"valor\":" + valor + ",\"data\":\"2026-12-07\"}";
	}

	private ResultActions send(MockHttpServletRequestBuilder builder, String role) throws Exception {
		return mockMvc.perform(builder.header(HttpHeaders.AUTHORIZATION, bearer(role)));
	}

	private ResultActions create(String url, String role, UUID key, String json) throws Exception {
		return send(post(url).header("Idempotency-Key", key.toString()).contentType(MediaType.APPLICATION_JSON)
				.content(json), role);
	}

	private String createdId(String url, String idField) throws Exception {
		String body = create(url, "FUNCIONARIO", UUID.randomUUID(), entry("45.00")).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\"" + idField + "\":\"([^\"]+)\"")
				.matcher(body);
		matcher.find();
		return matcher.group(1);
	}

	// --- autenticação e perfis ---

	@Test
	void everyRouteRequiresAuthentication() throws Exception {
		UUID id = UUID.randomUUID();
		String json = entry("45.00");
		MockHttpServletRequestBuilder[] requests = {
				post(REVENUES).header("Idempotency-Key", id.toString()).contentType(MediaType.APPLICATION_JSON).content(json),
				get(REVENUES), get(REVENUES + "/" + id),
				put(REVENUES + "/" + id).contentType(MediaType.APPLICATION_JSON).content(json),
				delete(REVENUES + "/" + id),
				post(EXPENSES).header("Idempotency-Key", id.toString()).contentType(MediaType.APPLICATION_JSON).content(json),
				get(EXPENSES), get(EXPENSES + "/" + id),
				put(EXPENSES + "/" + id).contentType(MediaType.APPLICATION_JSON).content(json),
				delete(EXPENSES + "/" + id),
				post(EXPENSES + "/" + id + "/payment").contentType(MediaType.APPLICATION_JSON)
						.content("{\"dataPagamento\":\"2026-12-07\"}"),
				get(CASH_FLOW + "?startDate=2026-12-01&endDate=2026-12-31"),
				get(REPORTS + "?startDate=2026-12-01&endDate=2026-12-31&groupBy=DAY") };
		for (MockHttpServletRequestBuilder request : requests) {
			mockMvc.perform(request).andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.status").value(401))
					.andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
					.andExpect(jsonPath("$.message").exists())
					.andExpect(jsonPath("$.path").exists())
					.andExpect(jsonPath("$.timestamp").exists());
		}
		org.assertj.core.api.Assertions.assertThat(ledger.manualRevenues).isEmpty();
		org.assertj.core.api.Assertions.assertThat(ledger.expenses).isEmpty();
	}

	@Test
	void invalidExpiredOrWronglySignedTokenReturns401EvenOnOwnerOnlyRoutes() throws Exception {
		for (String authorization : new String[] { "Bearer abc", "Basic abc",
				"Bearer " + TestTokens.token(TestTokens.SECRET, "PROPRIETARIO", Instant.now().minusSeconds(5)),
				"Bearer " + TestTokens.token("ffffffffffffffffffffffffffffffff", "PROPRIETARIO",
						Instant.now().plusSeconds(60)) }) {
			mockMvc.perform(get(CASH_FLOW + "?startDate=2026-12-01&endDate=2026-12-31")
					.header(HttpHeaders.AUTHORIZATION, authorization)).andExpect(status().isUnauthorized());
			mockMvc.perform(get(REVENUES).header(HttpHeaders.AUTHORIZATION, authorization))
					.andExpect(status().isUnauthorized());
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "PROPRIETARIO", "FUNCIONARIO" })
	void bothRolesAdministerRevenuesAndExpenses(String role) throws Exception {
		String revenueId = createdIdAs(REVENUES, "revenueId", role);
		String expenseId = createdIdAs(EXPENSES, "expenseId", role);

		send(get(REVENUES), role).andExpect(status().isOk());
		send(get(REVENUES + "/" + revenueId), role).andExpect(status().isOk());
		send(put(REVENUES + "/" + revenueId).contentType(MediaType.APPLICATION_JSON).content(entry("46.00")), role)
				.andExpect(status().isOk());
		send(get(EXPENSES), role).andExpect(status().isOk());
		send(get(EXPENSES + "/" + expenseId), role).andExpect(status().isOk());
		send(put(EXPENSES + "/" + expenseId).contentType(MediaType.APPLICATION_JSON).content(entry("47.00")), role)
				.andExpect(status().isOk());
		send(post(EXPENSES + "/" + expenseId + "/payment").contentType(MediaType.APPLICATION_JSON)
				.content("{\"dataPagamento\":\"2026-12-08\"}"), role).andExpect(status().isOk());
		send(delete(EXPENSES + "/" + expenseId), role).andExpect(status().isNoContent());
		send(delete(REVENUES + "/" + revenueId), role).andExpect(status().isNoContent());
	}

	private String createdIdAs(String url, String idField, String role) throws Exception {
		String body = create(url, role, UUID.randomUUID(), entry("45.00")).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\"" + idField + "\":\"([^\"]+)\"")
				.matcher(body);
		matcher.find();
		return matcher.group(1);
	}

	@Test
	void onlyTheOwnerAccessesCashFlowAndReports() throws Exception {
		String cashFlow = CASH_FLOW + "?startDate=2026-12-01&endDate=2026-12-31";
		String report = REPORTS + "?startDate=2026-12-01&endDate=2026-12-31&groupBy=MONTH";

		for (String url : new String[] { cashFlow, report }) {
			send(get(url), "FUNCIONARIO").andExpect(status().isForbidden())
					.andExpect(jsonPath("$.status").value(403))
					.andExpect(jsonPath("$.code").value("FORBIDDEN"))
					.andExpect(jsonPath("$.path").exists())
					.andExpect(jsonPath("$.timestamp").exists());
			send(get(url), "PROPRIETARIO").andExpect(status().isOk());
		}
		// Perfil é verificado antes da validação: funcionário com parâmetros inválidos recebe 403, não 400.
		send(get(CASH_FLOW), "FUNCIONARIO").andExpect(status().isForbidden());
		send(get(REPORTS + "?groupBy=XYZ"), "FUNCIONARIO").andExpect(status().isForbidden());
	}

	// --- receitas manuais ---

	@Test
	void creationRequiresAValidIdempotencyKey() throws Exception {
		send(post(REVENUES).contentType(MediaType.APPLICATION_JSON).content(entry("45.00")), "FUNCIONARIO")
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		send(post(EXPENSES).contentType(MediaType.APPLICATION_JSON).content(entry("45.00")), "FUNCIONARIO")
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		for (String invalid : new String[] { "abc", "123", "", "1-1-1-1-1", "zzzzzzzz-zzzz-zzzz-zzzz-zzzzzzzzzzzz" }) {
			send(post(REVENUES).header("Idempotency-Key", invalid).contentType(MediaType.APPLICATION_JSON)
					.content(entry("45.00")), "FUNCIONARIO").andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
			send(post(EXPENSES).header("Idempotency-Key", invalid).contentType(MediaType.APPLICATION_JSON)
					.content(entry("45.00")), "FUNCIONARIO").andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		}
		org.assertj.core.api.Assertions.assertThat(ledger.manualRevenues).isEmpty();
		org.assertj.core.api.Assertions.assertThat(ledger.expenses).isEmpty();
	}

	@Test
	void revenueCreationReplayAndConflict() throws Exception {
		UUID key = UUID.randomUUID();

		String first = create(REVENUES, "FUNCIONARIO", key, entry("45")).andExpect(status().isCreated())
				.andExpect(jsonPath("$.revenueId").exists())
				.andExpect(jsonPath("$.origem").value("MANUAL"))
				.andExpect(jsonPath("$.saleId", nullValue()))
				.andExpect(jsonPath("$.descricao").value("Corte de chaves"))
				.andExpect(jsonPath("$.valor").value(45.00))
				.andExpect(jsonPath("$.data").value("2026-12-07"))
				.andExpect(jsonPath("$.createdAt", matchesPattern(".*Z$")))
				.andReturn().getResponse().getContentAsString();

		create(REVENUES, "PROPRIETARIO", key, entry("45.00")).andExpect(status().isOk())
				.andExpect(content().json(first));
		create(REVENUES, "FUNCIONARIO", key, entry("46.00")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"))
				.andExpect(jsonPath("$.path").value(REVENUES))
				.andExpect(jsonPath("$.timestamp").exists());
		send(get(REVENUES), "FUNCIONARIO").andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void replayAfterEditAndAfterRemovalFollowTheKeyPolicy() throws Exception {
		UUID key = UUID.randomUUID();
		String created = create(REVENUES, "FUNCIONARIO", key, entry("45.00")).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		String id = created.replaceAll(".*\"revenueId\":\"([^\"]+)\".*", "$1");

		send(put(REVENUES + "/" + id).contentType(MediaType.APPLICATION_JSON)
				.content("{\"descricao\":\"Editada\",\"valor\":99.90,\"data\":\"2026-12-09\"}"), "FUNCIONARIO")
				.andExpect(status().isOk());
		create(REVENUES, "FUNCIONARIO", key, entry("45.00")).andExpect(status().isOk())
				.andExpect(jsonPath("$.revenueId").value(id))
				.andExpect(jsonPath("$.descricao").value("Editada"))
				.andExpect(jsonPath("$.valor").value(99.90))
				.andExpect(jsonPath("$.data").value("2026-12-09"));

		send(delete(REVENUES + "/" + id), "FUNCIONARIO").andExpect(status().isNoContent());
		create(REVENUES, "FUNCIONARIO", key, entry("10.00")).andExpect(status().isCreated())
				.andExpect(jsonPath("$.revenueId").exists());
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "0.00", "-1", "45.001", "12345678901.00", "\"abc\"", "null", "true", "[]" })
	void invalidValueReturns400(String valor) throws Exception {
		create(REVENUES, "FUNCIONARIO", UUID.randomUUID(), entry(valor)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.path").value(REVENUES));
		create(EXPENSES, "FUNCIONARIO", UUID.randomUUID(), entry(valor)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		org.assertj.core.api.Assertions.assertThat(ledger.manualRevenues).isEmpty();
		org.assertj.core.api.Assertions.assertThat(ledger.expenses).isEmpty();
	}

	@Test
	void maximumValueIsAcceptedAndValueAboveIsRejected() throws Exception {
		create(REVENUES, "FUNCIONARIO", UUID.randomUUID(), entry("9999999999.99")).andExpect(status().isCreated())
				.andExpect(jsonPath("$.valor").value(9999999999.99));
		create(REVENUES, "FUNCIONARIO", UUID.randomUUID(), entry("10000000000.00"))
				.andExpect(status().isBadRequest());
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"{}",
			"{\"valor\":10.00,\"data\":\"2026-12-07\"}",
			"{\"descricao\":\"   \",\"valor\":10.00,\"data\":\"2026-12-07\"}",
			"{\"descricao\":\"ok\",\"data\":\"2026-12-07\"}",
			"{\"descricao\":\"ok\",\"valor\":10.00}",
			"{\"descricao\":\"ok\",\"valor\":10.00,\"data\":\"2026-02-30\"}",
			"{\"descricao\":\"ok\",\"valor\":10.00,\"data\":\"2026-12-7\"}",
			"{\"descricao\":\"ok\",\"valor\":10.00,\"data\":\"07/12/2026\"}",
			"{\"descricao\":\"ok\",\"valor\":10.00,\"data\":\"2026-12-07T10:00:00\"}",
			"{\"descricao\":\"ok\",\"valor\":10.00,\"data\":20261207}",
			"não é json",
			"" })
	void invalidBodyReturns400(String json) throws Exception {
		create(REVENUES, "FUNCIONARIO", UUID.randomUUID(), json).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		create(EXPENSES, "FUNCIONARIO", UUID.randomUUID(), json).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void descriptionLongerThan255CharactersIsRejected() throws Exception {
		String json = "{\"descricao\":\"" + "x".repeat(256) + "\",\"valor\":10.00,\"data\":\"2026-12-07\"}";

		create(REVENUES, "FUNCIONARIO", UUID.randomUUID(), json).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void clientCannotSetServerManagedFields() throws Exception {
		String json = "{\"descricao\":\"ok\",\"valor\":10.00,\"data\":\"2026-12-07\",\"estado\":\"PAGA\","
				+ "\"dataPagamento\":\"2026-12-01\",\"origem\":\"VENDA\",\"createdAt\":\"2000-01-01T00:00:00Z\"}";

		create(EXPENSES, "FUNCIONARIO", UUID.randomUUID(), json).andExpect(status().isCreated())
				.andExpect(jsonPath("$.estado").value("PENDENTE"))
				.andExpect(jsonPath("$.dataPagamento", nullValue()));
		create(REVENUES, "FUNCIONARIO", UUID.randomUUID(), json).andExpect(status().isCreated())
				.andExpect(jsonPath("$.origem").value("MANUAL"));
	}

	@Test
	void unknownRevenueReturns404AndMalformedIdReturns400() throws Exception {
		UUID id = UUID.randomUUID();

		send(get(REVENUES + "/" + id), "FUNCIONARIO").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.code").value("REVENUE_NOT_FOUND"))
				.andExpect(jsonPath("$.path").value(REVENUES + "/" + id));
		send(put(REVENUES + "/" + id).contentType(MediaType.APPLICATION_JSON).content(entry("1.00")), "FUNCIONARIO")
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("REVENUE_NOT_FOUND"));
		send(delete(REVENUES + "/" + id), "FUNCIONARIO").andExpect(status().isNotFound());
		send(get(REVENUES + "/nao-e-uuid"), "FUNCIONARIO").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void saleRevenueIsListedAndReadableButReadOnly() throws Exception {
		UUID saleId = UUID.randomUUID();
		ledger.addSaleRevenue(saleId, "60.00", Instant.parse("2026-12-08T01:30:00Z"));

		send(get(REVENUES + "/" + saleId), "FUNCIONARIO").andExpect(status().isOk())
				.andExpect(jsonPath("$.revenueId").value(saleId.toString()))
				.andExpect(jsonPath("$.origem").value("VENDA"))
				.andExpect(jsonPath("$.saleId").value(saleId.toString()))
				.andExpect(jsonPath("$.descricao", nullValue()))
				.andExpect(jsonPath("$.valor").value(60.00))
				.andExpect(jsonPath("$.data").value("2026-12-07"))
				.andExpect(jsonPath("$.createdAt").value("2026-12-08T01:30:00Z"));
		send(get(REVENUES), "FUNCIONARIO").andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].origem").value("VENDA"));
		send(put(REVENUES + "/" + saleId).contentType(MediaType.APPLICATION_JSON).content(entry("1.00")),
				"PROPRIETARIO").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("REVENUE_READ_ONLY"));
		send(delete(REVENUES + "/" + saleId), "PROPRIETARIO").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("REVENUE_READ_ONLY"));
		org.assertj.core.api.Assertions.assertThat(ledger.saleRevenues).containsKey(saleId);
	}

	@Test
	void revenueListUsesPaginationDefaultsAndEnvelope() throws Exception {
		createdId(REVENUES, "revenueId");

		send(get(REVENUES), "FUNCIONARIO").andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.totalPages").value(1));
		send(get(REVENUES + "?page=1&size=5"), "FUNCIONARIO").andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(0))
				.andExpect(jsonPath("$.page").value(1))
				.andExpect(jsonPath("$.size").value(5));
	}

	@ParameterizedTest
	@ValueSource(strings = { "page=-1", "size=0", "size=101", "size=-3", "page=abc", "size=abc", "page=1.5" })
	void invalidPaginationReturns400(String query) throws Exception {
		send(get(REVENUES + "?" + query), "FUNCIONARIO").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		send(get(EXPENSES + "?" + query), "FUNCIONARIO").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	// --- despesas ---

	@Test
	void expenseCreationReplayConflictAndPaymentFlow() throws Exception {
		UUID key = UUID.randomUUID();

		String created = create(EXPENSES, "FUNCIONARIO", key, entry("320.50")).andExpect(status().isCreated())
				.andExpect(jsonPath("$.expenseId").exists())
				.andExpect(jsonPath("$.descricao").value("Corte de chaves"))
				.andExpect(jsonPath("$.valor").value(320.50))
				.andExpect(jsonPath("$.data").value("2026-12-07"))
				.andExpect(jsonPath("$.estado").value("PENDENTE"))
				.andExpect(jsonPath("$.dataPagamento", nullValue()))
				.andExpect(jsonPath("$.createdAt", matchesPattern(".*Z$")))
				.andReturn().getResponse().getContentAsString();
		String id = created.replaceAll(".*\"expenseId\":\"([^\"]+)\".*", "$1");

		create(EXPENSES, "FUNCIONARIO", key, entry("320.5")).andExpect(status().isOk())
				.andExpect(content().json(created));
		create(EXPENSES, "FUNCIONARIO", key, entry("1.00")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));

		String pay = EXPENSES + "/" + id + "/payment";
		send(post(pay).contentType(MediaType.APPLICATION_JSON).content("{\"dataPagamento\":\"2026-12-01\"}"),
				"FUNCIONARIO").andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PAGA"))
				.andExpect(jsonPath("$.dataPagamento").value("2026-12-01"))
				.andExpect(jsonPath("$.data").value("2026-12-07"));
		send(post(pay).contentType(MediaType.APPLICATION_JSON).content("{\"dataPagamento\":\"2026-12-01\"}"),
				"PROPRIETARIO").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("PAGA"));
		send(post(pay).contentType(MediaType.APPLICATION_JSON).content("{\"dataPagamento\":\"2026-12-02\"}"),
				"FUNCIONARIO").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EXPENSE_ALREADY_PAID"));
		send(get(EXPENSES + "/" + id), "FUNCIONARIO").andExpect(jsonPath("$.dataPagamento").value("2026-12-01"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"dataPagamento\":null}", "{\"dataPagamento\":\"2026-02-30\"}",
			"{\"dataPagamento\":\"01/12/2026\"}", "{\"dataPagamento\":20261201}", "não é json", "" })
	void invalidPaymentReturns400(String json) throws Exception {
		String id = createdId(EXPENSES, "expenseId");

		send(post(EXPENSES + "/" + id + "/payment").contentType(MediaType.APPLICATION_JSON).content(json),
				"FUNCIONARIO").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		send(get(EXPENSES + "/" + id), "FUNCIONARIO").andExpect(jsonPath("$.estado").value("PENDENTE"));
	}

	@Test
	void unknownExpenseReturns404() throws Exception {
		UUID id = UUID.randomUUID();

		send(get(EXPENSES + "/" + id), "FUNCIONARIO").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("EXPENSE_NOT_FOUND"))
				.andExpect(jsonPath("$.path").value(EXPENSES + "/" + id));
		send(delete(EXPENSES + "/" + id), "FUNCIONARIO").andExpect(status().isNotFound());
		send(post(EXPENSES + "/" + id + "/payment").contentType(MediaType.APPLICATION_JSON)
				.content("{\"dataPagamento\":\"2026-12-01\"}"), "FUNCIONARIO").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("EXPENSE_NOT_FOUND"));
		send(get(EXPENSES + "/nao-e-uuid"), "FUNCIONARIO").andExpect(status().isBadRequest());
	}

	// --- fluxo de caixa e relatórios ---

	@Test
	void cashFlowAndReportReturnTheDocumentedShapes() throws Exception {
		create(REVENUES, "FUNCIONARIO", UUID.randomUUID(),
				"{\"descricao\":\"r\",\"valor\":1500.00,\"data\":\"2026-12-10\"}").andExpect(status().isCreated());
		String expenseId = createExpense("320.50", "2026-12-05");
		send(post(EXPENSES + "/" + expenseId + "/payment").contentType(MediaType.APPLICATION_JSON)
				.content("{\"dataPagamento\":\"2026-12-12\"}"), "FUNCIONARIO").andExpect(status().isOk());

		send(get(CASH_FLOW + "?startDate=2026-12-01&endDate=2026-12-31"), "PROPRIETARIO")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.startDate").value("2026-12-01"))
				.andExpect(jsonPath("$.endDate").value("2026-12-31"))
				.andExpect(jsonPath("$.entradas").value(1500.00))
				.andExpect(jsonPath("$.despesasPagas").value(320.50))
				.andExpect(jsonPath("$.saldo").value(1179.50));
		send(get(REPORTS + "?startDate=2026-12-01&endDate=2026-12-31&groupBy=MONTH"), "PROPRIETARIO")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.groupBy").value("MONTH"))
				.andExpect(jsonPath("$.periodos.length()").value(1))
				.andExpect(jsonPath("$.periodos[0].periodo").value("2026-12"))
				.andExpect(jsonPath("$.periodos[0].entradas").value(1500.00))
				.andExpect(jsonPath("$.periodos[0].despesasPagas").value(320.50))
				.andExpect(jsonPath("$.periodos[0].saldo").value(1179.50))
				.andExpect(jsonPath("$.totais.entradas").value(1500.00))
				.andExpect(jsonPath("$.totais.despesasPagas").value(320.50))
				.andExpect(jsonPath("$.totais.saldo").value(1179.50));
		send(get(REPORTS + "?startDate=2026-12-01&endDate=2026-12-31&groupBy=DAY"), "PROPRIETARIO")
				.andExpect(jsonPath("$.periodos.length()").value(2))
				.andExpect(jsonPath("$.periodos[0].periodo").value("2026-12-10"))
				.andExpect(jsonPath("$.periodos[1].periodo").value("2026-12-12"));
	}

	private String createExpense(String valor, String data) throws Exception {
		String body = create(EXPENSES, "FUNCIONARIO", UUID.randomUUID(),
				"{\"descricao\":\"d\",\"valor\":" + valor + ",\"data\":\"" + data + "\"}")
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return body.replaceAll(".*\"expenseId\":\"([^\"]+)\".*", "$1");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "?startDate=2026-12-01", "?endDate=2026-12-31",
			"?startDate=2026-12-31&endDate=2026-12-01", "?startDate=2026-02-30&endDate=2026-12-31",
			"?startDate=abc&endDate=2026-12-31", "?startDate=2026-12-01&endDate=31/12/2026" })
	void invalidCashFlowParametersReturn400(String query) throws Exception {
		send(get(CASH_FLOW + query), "PROPRIETARIO").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.path").value(CASH_FLOW));
	}

	@ParameterizedTest
	@ValueSource(strings = { "?startDate=2026-12-01&endDate=2026-12-31",
			"?startDate=2026-12-01&endDate=2026-12-31&groupBy=WEEK",
			"?startDate=2026-12-01&endDate=2026-12-31&groupBy=day",
			"?startDate=2026-12-31&endDate=2026-12-01&groupBy=DAY",
			"?endDate=2026-12-31&groupBy=DAY", "?startDate=2026-12-01&groupBy=DAY" })
	void invalidReportParametersReturn400(String query) throws Exception {
		send(get(REPORTS + query), "PROPRIETARIO").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void unexpectedErrorReturns500WithoutInternals() throws Exception {
		org.mockito.Mockito.when(ledger.manualRepository.count()).thenThrow(new IllegalStateException("detalhe interno"));

		send(get(REVENUES), "FUNCIONARIO").andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.status").value(500))
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andExpect(jsonPath("$.message").value("Erro inesperado."))
				.andExpect(jsonPath("$.path").value(REVENUES));
	}
}
