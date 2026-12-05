package br.com.ferragista.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.sun.net.httpserver.HttpServer;

/**
 * Confirma que um 500 devolvido por um serviço ativo é repassado sem alteração de status ou corpo.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UpstreamErrorPassthroughTests {

	private static final String UPSTREAM_BODY = "{\"origem\":\"servico-ativo\",\"erro\":\"falha interna\"}";

	private static final HttpServer UPSTREAM = startUpstream();

	@DynamicPropertySource
	static void routeFinancialToUpstream(DynamicPropertyRegistry registry) {
		registry.add("FINANCIAL_SERVICE_URL", () -> "http://localhost:" + UPSTREAM.getAddress().getPort());
	}

	@AfterAll
	static void stopUpstream() {
		UPSTREAM.stop(0);
	}

	@Autowired
	private Environment environment;

	@Test
	void forwardsUpstream500WithoutChangingStatusOrBody() throws Exception {
		String gatewayPort = environment.getRequiredProperty("local.server.port");
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + gatewayPort + "/api/v1/financial/x"))
				.GET().build();

		HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());

		assertThat(response.statusCode()).isEqualTo(500);
		assertThat(response.body()).isEqualTo(UPSTREAM_BODY);
	}

	private static HttpServer startUpstream() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
			server.createContext("/", exchange -> {
				byte[] body = UPSTREAM_BODY.getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().add("Content-Type", "application/json");
				exchange.sendResponseHeaders(500, body.length);
				exchange.getResponseBody().write(body);
				exchange.close();
			});
			server.start();
			return server;
		}
		catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
