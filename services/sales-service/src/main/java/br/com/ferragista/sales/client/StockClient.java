package br.com.ferragista.sales.client;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import br.com.ferragista.sales.dto.RequestedItem;

/**
 * Chamadas internas ao Product/Stock. Encaminha o cabeçalho {@code Authorization} original; não usa token de
 * serviço. Nunca lança exceção por falha da chamada: classifica o resultado para o fluxo de venda decidir.
 */
@Component
public class StockClient {

	static final String COMPENSATED_STATE = "COMPENSADO";

	private static final Logger log = LoggerFactory.getLogger(StockClient.class);

	private final RestClient restClient;

	public StockClient(@Qualifier("stockRestClient") RestClient restClient) {
		this.restClient = restClient;
	}

	/** {@code POST /internal/stock/sales}: confere todos os itens e baixa o estoque (tudo ou nada). */
	public StockReservationResult reserve(String authorization, UUID saleId, List<RequestedItem> items) {
		StockContract.ReserveRequest body = new StockContract.ReserveRequest(saleId,
				items.stream().map(item -> new StockContract.ReserveRequest.Item(item.produtoId(), item.quantidade()))
						.toList());
		try {
			return restClient.post()
					.uri("/internal/stock/sales")
					.header(HttpHeaders.AUTHORIZATION, authorization)
					.contentType(MediaType.APPLICATION_JSON)
					.body(body)
					.exchange((request, response) -> {
						HttpStatusCode status = response.getStatusCode();
						if (status.is2xxSuccessful()) {
							StockContract.ReserveResponse parsed = response.bodyTo(StockContract.ReserveResponse.class);
							return parsed == null
									? new StockReservationResult.Unconfirmed(true, "resposta de baixa sem corpo")
									: new StockReservationResult.Confirmed(parsed);
						}
						return classifyError(status, readError(response));
					});
		}
		catch (RuntimeException ex) {
			log.warn("Baixa de estoque sem confirmação para a venda {}: {}", saleId, ex.getClass().getSimpleName());
			return new StockReservationResult.Unconfirmed(true, "falha de comunicação ou resposta ilegível");
		}
	}

	/** {@code POST /internal/stock/sales/{saleId}/compensation}, sem corpo. */
	public CompensationResult compensate(String authorization, UUID saleId) {
		try {
			return restClient.post()
					.uri("/internal/stock/sales/{saleId}/compensation", saleId)
					.header(HttpHeaders.AUTHORIZATION, authorization)
					.exchange((request, response) -> {
						if (!response.getStatusCode().is2xxSuccessful()) {
							log.warn("Compensação da venda {} recusada pelo estoque: HTTP {}", saleId,
									response.getStatusCode().value());
							return CompensationResult.FAILED;
						}
						StockContract.CompensationResponse parsed = response
								.bodyTo(StockContract.CompensationResponse.class);
						boolean confirmed = parsed != null && COMPENSATED_STATE.equals(parsed.estado())
								&& saleId.equals(parsed.saleId());
						return confirmed ? CompensationResult.COMPENSATED : CompensationResult.FAILED;
					});
		}
		catch (RuntimeException ex) {
			log.warn("Compensação da venda {} sem confirmação: {}", saleId, ex.getClass().getSimpleName());
			return CompensationResult.FAILED;
		}
	}

	private static StockContract.ErrorBody readError(
			RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse response) {
		try {
			return response.bodyTo(StockContract.ErrorBody.class);
		}
		catch (RuntimeException ex) {
			return null;
		}
	}

	private static StockReservationResult classifyError(HttpStatusCode status, StockContract.ErrorBody error) {
		String code = error == null ? null : error.code();
		int value = status.value();
		if (value == 409 && "INSUFFICIENT_STOCK".equals(code)) {
			return new StockReservationResult.InsufficientStock(
					error.detalhes() == null ? List.of() : error.detalhes());
		}
		if (value == 404 && "PRODUCT_NOT_FOUND".equals(code)) {
			return new StockReservationResult.ProductNotFound();
		}
		if (value == 409 && "CONCURRENT_OPERATION".equals(code)) {
			return new StockReservationResult.Unconfirmed(true, "CONCURRENT_OPERATION");
		}
		if (status.is5xxServerError()) {
			return new StockReservationResult.Unconfirmed(true, "HTTP " + value);
		}
		// 400, 401, SALE_ID_CONFLICT etc.: reenviar o mesmo pedido não muda o resultado.
		return new StockReservationResult.Unconfirmed(false, "HTTP " + value + (code == null ? "" : " " + code));
	}

	/** Resultado da compensação: só {@code COMPENSATED} permite marcar a venda como cancelada. */
	public enum CompensationResult {
		COMPENSATED,
		FAILED
	}
}
