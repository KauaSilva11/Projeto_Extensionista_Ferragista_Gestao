package br.com.ferragista.sales.client;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Chamada interna ao Financial: {@code POST /internal/financial/revenues} com saleId e valor total. O contrato
 * documentado só define esses dois dados; qualquer resposta 2xx confirma o registro. O cabeçalho
 * {@code Authorization} original é encaminhado.
 */
@Component
public class FinancialClient {

	private static final Logger log = LoggerFactory.getLogger(FinancialClient.class);

	private final RestClient restClient;

	public FinancialClient(@Qualifier("financialRestClient") RestClient restClient) {
		this.restClient = restClient;
	}

	public RevenueResult registerRevenue(String authorization, UUID saleId, BigDecimal valorTotal) {
		try {
			return restClient.post()
					.uri("/internal/financial/revenues")
					.header(HttpHeaders.AUTHORIZATION, authorization)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new RevenueRequest(saleId, valorTotal))
					.exchange((request, response) -> {
						if (response.getStatusCode().is2xxSuccessful()) {
							return RevenueResult.REGISTERED;
						}
						// Contrato do Financial sem códigos de erro definidos (seção 16.2): qualquer resposta
						// que não seja 2xx (4xx ou 5xx) não garante que a receita não foi registrada. Um 409,
						// por exemplo, pode indicar receita já existente para o saleId.
						log.warn("Financeiro respondeu HTTP {} para a venda {}: resultado não confirmado",
								response.getStatusCode().value(), saleId);
						return RevenueResult.UNCONFIRMED;
					});
		}
		catch (RuntimeException ex) {
			if (isConnectionRefused(ex)) {
				log.warn("Financeiro inacessível para a venda {}: conexão recusada", saleId);
				return RevenueResult.FAILED;
			}
			log.warn("Registro de receita da venda {} sem confirmação: {}", saleId, ex.getClass().getSimpleName());
			return RevenueResult.UNCONFIRMED;
		}
	}

	/** Corpo enviado ao Financial. */
	public record RevenueRequest(UUID saleId, BigDecimal valorTotal) {
	}

	/**
	 * {@code REGISTERED}: resposta 2xx. {@code FAILED}: somente conexão recusada antes de qualquer comunicação
	 * HTTP, a requisição não chegou ao Financial e a venda pode ser cancelada após compensação. {@code UNCONFIRMED}:
	 * qualquer resposta 4xx ou 5xx, timeout ou falha com entrega incerta; a receita pode existir.
	 */
	public enum RevenueResult {
		REGISTERED,
		FAILED,
		UNCONFIRMED
	}

	private static boolean isConnectionRefused(Throwable throwable) {
		for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
			if (cause instanceof ConnectException) {
				return true;
			}
		}
		return false;
	}
}
