package br.com.ferragista.gateway;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;

import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;

import reactor.core.publisher.Mono;

/**
 * Responde 503 quando o Gateway não consegue conectar ao serviço de destino.
 * Qualquer outra falha segue para o tratador padrão. Respostas 500 devolvidas por um
 * serviço ativo não geram exceção no Gateway e são repassadas sem alteração.
 */
@Component
@Order(-2)
class ServiceUnavailableExceptionHandler implements WebExceptionHandler {

	@Override
	public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
		if (!isConnectFailure(ex) || exchange.getResponse().isCommitted()) {
			return Mono.error(ex);
		}

		String path = exchange.getRequest().getPath().value()
				.replace("\\", "\\\\").replace("\"", "\\\"");
		String body = "{\"timestamp\":\"" + OffsetDateTime.now() + "\","
				+ "\"status\":503,"
				+ "\"code\":\"SERVICE_UNAVAILABLE\","
				+ "\"message\":\"Serviço indisponível no momento. Tente novamente mais tarde.\","
				+ "\"path\":\"" + path + "\"}";

		exchange.getResponse().setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
		exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
		DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
		return exchange.getResponse().writeWith(Mono.just(buffer));
	}

	private boolean isConnectFailure(Throwable ex) {
		for (Throwable t = ex; t != null; t = t.getCause()) {
			if (t instanceof ConnectException) {
				return true;
			}
			if (t.getCause() == t) {
				break;
			}
		}
		return false;
	}
}
