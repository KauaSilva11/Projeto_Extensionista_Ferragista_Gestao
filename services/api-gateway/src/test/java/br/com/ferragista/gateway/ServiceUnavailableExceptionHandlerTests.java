package br.com.ferragista.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ConnectException;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import reactor.test.StepVerifier;

class ServiceUnavailableExceptionHandlerTests {

	private final ServiceUnavailableExceptionHandler handler = new ServiceUnavailableExceptionHandler();

	@Test
	void returns503WhenConnectionToServiceFails() {
		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/sales"));
		Throwable failure = new RuntimeException("falha", new ConnectException("Connection refused"));

		StepVerifier.create(handler.handle(exchange, failure)).verifyComplete();

		assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		assertThat(exchange.getResponse().getBodyAsString().block())
				.contains("\"status\":503", "\"code\":\"SERVICE_UNAVAILABLE\"", "\"path\":\"/api/v1/sales\"");
	}

	@Test
	void leavesOtherFailuresToDefaultHandler() {
		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/sales"));
		IllegalStateException failure = new IllegalStateException("outro erro");

		StepVerifier.create(handler.handle(exchange, failure)).expectErrorMatches(e -> e == failure).verify();

		assertThat(exchange.getResponse().getStatusCode()).isNull();
	}
}
