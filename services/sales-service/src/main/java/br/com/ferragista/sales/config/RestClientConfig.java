package br.com.ferragista.sales.config;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Clientes REST para as chamadas internas (Product/Stock e Financial), com timeouts de conexão e leitura. */
@Configuration
public class RestClientConfig {

	@Bean
	RestClient stockRestClient(@Value("${sales.clients.stock-base-url}") String baseUrl,
			@Value("${sales.clients.connect-timeout-ms}") long connectTimeoutMs,
			@Value("${sales.clients.read-timeout-ms}") long readTimeoutMs) {
		return build(baseUrl, connectTimeoutMs, readTimeoutMs);
	}

	@Bean
	RestClient financialRestClient(@Value("${sales.clients.financial-base-url}") String baseUrl,
			@Value("${sales.clients.connect-timeout-ms}") long connectTimeoutMs,
			@Value("${sales.clients.read-timeout-ms}") long readTimeoutMs) {
		return build(baseUrl, connectTimeoutMs, readTimeoutMs);
	}

	private static RestClient build(String baseUrl, long connectTimeoutMs, long readTimeoutMs) {
		HttpClient httpClient = HttpClient.newBuilder()
				.version(HttpClient.Version.HTTP_1_1)
				.connectTimeout(Duration.ofMillis(connectTimeoutMs))
				.build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
		return RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
	}
}
