package br.com.ferragista.sales.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import br.com.ferragista.sales.client.FinancialClient;
import br.com.ferragista.sales.client.FinancialClient.RevenueResult;
import br.com.ferragista.sales.client.StockClient;
import br.com.ferragista.sales.client.StockClient.CompensationResult;
import br.com.ferragista.sales.client.StockContract;
import br.com.ferragista.sales.client.StockReservationResult;
import br.com.ferragista.sales.dto.CreateSaleRequest;
import br.com.ferragista.sales.dto.RequestedItem;
import br.com.ferragista.sales.dto.SaleResponse;
import br.com.ferragista.sales.entity.SaleStatus;
import br.com.ferragista.sales.exception.ApiException;

/**
 * Coordena o fluxo de venda (seção 5 de {@code docs/arquitetura-servicos}): grava a venda como PENDENTE, baixa o
 * estoque, registra a receita e conclui, cancela (com compensação) ou deixa pendente de reconciliação manual.
 * Não mantém transação de banco aberta durante as chamadas HTTP.
 */
@Service
public class SaleService {

	static final String REASON_INSUFFICIENT_STOCK = "INSUFFICIENT_STOCK";
	static final String REASON_PRODUCT_NOT_FOUND = "PRODUCT_NOT_FOUND";
	static final String REASON_STOCK_UNCONFIRMED = "STOCK_UNCONFIRMED";
	static final String REASON_REVENUE_FAILED = "REVENUE_FAILED";
	static final String REASON_REVENUE_UNCONFIRMED = "REVENUE_UNCONFIRMED";
	static final String REASON_COMPENSATION_FAILED = "COMPENSATION_FAILED";
	static final String REASON_INTERNAL_FAILURE = "INTERNAL_FAILURE";
	static final String REASON_TOTAL_LIMIT_EXCEEDED = "TOTAL_LIMIT_EXCEEDED";

	/** Máximo de {@code valorTotal} (seção 17.2): {@code NUMERIC(12,2)}, ou seja, 9.999.999.999,99. */
	static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999.99");

	private static final Logger log = LoggerFactory.getLogger(SaleService.class);

	private final SaleRecorder recorder;
	private final StockClient stockClient;
	private final FinancialClient financialClient;

	public SaleService(SaleRecorder recorder, StockClient stockClient, FinancialClient financialClient) {
		this.recorder = recorder;
		this.stockClient = stockClient;
		this.financialClient = financialClient;
	}

	/**
	 * Cria a venda. Retorna a venda concluída ou lança {@link ApiException} com o status HTTP e o corpo de erro
	 * documentados.
	 *
	 * @param authorization valor original do cabeçalho {@code Authorization}, encaminhado às chamadas internas
	 */
	public SaleResponse create(CreateSaleRequest request, String authorization, UUID userId) {
		List<RequestedItem> items = toRequestedItems(request);
		UUID saleId = UUID.randomUUID();
		recorder.createPending(saleId, userId, items);
		try {
			return process(saleId, items, authorization);
		}
		catch (ApiException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			// Falha inesperada (por exemplo, banco indisponível) depois que a venda existe: o estado real em
			// estoque e financeiro é desconhecido.
			log.error("Falha inesperada ao processar a venda {}; requer verificação manual", saleId, ex);
			markReconciliationQuietly(saleId, REASON_INTERNAL_FAILURE);
			throw reconciliation(saleId, "SALE_STATE_UNCONFIRMED",
					"Não foi possível confirmar o estado da venda. Informe o saleId à equipe.");
		}
	}

	private SaleResponse process(UUID saleId, List<RequestedItem> items, String authorization) {
		StockReservationResult stock = reserveWithSingleRetry(saleId, items, authorization);

		if (stock instanceof StockReservationResult.InsufficientStock insufficient) {
			recorder.updateStatus(saleId, SaleStatus.REJEITADA, REASON_INSUFFICIENT_STOCK);
			throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
					"Não há estoque suficiente para concluir a venda.", saleId, null, insufficient.detalhes());
		}
		if (stock instanceof StockReservationResult.ProductNotFound) {
			recorder.updateStatus(saleId, SaleStatus.REJEITADA, REASON_PRODUCT_NOT_FOUND);
			throw new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND",
					"Um ou mais produtos da venda não foram encontrados.", saleId, null, null);
		}

		Map<UUID, BigDecimal> prices = null;
		if (stock instanceof StockReservationResult.Confirmed confirmed) {
			prices = matchPrices(saleId, items, confirmed.response());
		}
		if (prices == null) {
			// Sem confirmação, ou confirmação que não bate com o pedido: a baixa pode ter ocorrido.
			recorder.updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO, REASON_STOCK_UNCONFIRMED);
			throw reconciliation(saleId, "STOCK_RESULT_UNCONFIRMED",
					"Não foi possível confirmar a baixa de estoque. A venda aguarda verificação manual.");
		}

		BigDecimal total = total(items, prices);
		if (total.compareTo(MAX_TOTAL) > 0) {
			// Acima do limite monetário (NUMERIC(12,2)): não persiste preços nem total e não chama o Financial.
			// A baixa já foi confirmada, então a venda só é cancelada depois de a compensação ser confirmada.
			throw cancelAfterTotalLimitExceeded(saleId, authorization);
		}
		recorder.recordStockConfirmed(saleId, prices, total);

		RevenueResult revenue = financialClient.registerRevenue(authorization, saleId, total);
		switch (revenue) {
			case REGISTERED -> {
				recorder.updateStatus(saleId, SaleStatus.CONCLUIDA, null);
				return toResponse(saleId, items, prices, total);
			}
			case FAILED -> throw cancelAfterRevenueFailure(saleId, authorization);
			case UNCONFIRMED -> {
				recorder.updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO, REASON_REVENUE_UNCONFIRMED);
				throw reconciliation(saleId, "REVENUE_UNCONFIRMED",
						"Não foi possível confirmar o registro da receita. A venda aguarda verificação manual.");
			}
		}
		throw new IllegalStateException("Resultado financeiro desconhecido: " + revenue);
	}

	/** Uma tentativa e, se o resultado for ambíguo, no máximo uma repetição idêntica (mesmo saleId e itens). */
	private StockReservationResult reserveWithSingleRetry(UUID saleId, List<RequestedItem> items,
			String authorization) {
		StockReservationResult result = stockClient.reserve(authorization, saleId, items);
		if (result instanceof StockReservationResult.Unconfirmed unconfirmed) {
			recorder.updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO, REASON_STOCK_UNCONFIRMED);
			if (unconfirmed.retryable()) {
				log.warn("Baixa da venda {} sem confirmação ({}); uma nova tentativa com o mesmo saleId",
						saleId, unconfirmed.reason());
				result = stockClient.reserve(authorization, saleId, items);
			}
		}
		return result;
	}

	/** Total acima do limite, com baixa confirmada: compensa o estoque e só cancela com a compensação confirmada. */
	private ApiException cancelAfterTotalLimitExceeded(UUID saleId, String authorization) {
		log.warn("Total da venda {} acima do limite de {}; solicitando compensação do estoque", saleId, MAX_TOTAL);
		CompensationResult compensation = stockClient.compensate(authorization, saleId);
		if (compensation == CompensationResult.COMPENSATED) {
			recorder.updateStatus(saleId, SaleStatus.CANCELADA, REASON_TOTAL_LIMIT_EXCEEDED);
			return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
					"itens: o valor total da venda excede o máximo de 9.999.999.999,99. "
							+ "A venda foi cancelada e o estoque restaurado.",
					saleId, SaleStatus.CANCELADA, null);
		}
		recorder.updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO, REASON_COMPENSATION_FAILED);
		return reconciliation(saleId, "COMPENSATION_FAILED",
				"O valor total excede o máximo permitido e não foi possível confirmar a restauração do estoque. "
						+ "A venda aguarda verificação manual.");
	}

	/** O financeiro falhou depois da baixa confirmada: decide cancelar e solicita a compensação do estoque. */
	private ApiException cancelAfterRevenueFailure(UUID saleId, String authorization) {
		CompensationResult compensation = stockClient.compensate(authorization, saleId);
		if (compensation == CompensationResult.COMPENSATED) {
			recorder.updateStatus(saleId, SaleStatus.CANCELADA, REASON_REVENUE_FAILED);
			return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "REVENUE_REGISTRATION_FAILED",
					"Não foi possível registrar a receita. A venda foi cancelada e o estoque restaurado.", saleId,
					SaleStatus.CANCELADA, null);
		}
		recorder.updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO, REASON_COMPENSATION_FAILED);
		return reconciliation(saleId, "COMPENSATION_FAILED",
				"Não foi possível registrar a receita nem confirmar a restauração do estoque. "
						+ "A venda aguarda verificação manual.");
	}

	private List<RequestedItem> toRequestedItems(CreateSaleRequest request) {
		List<RequestedItem> items = new ArrayList<>();
		Set<UUID> seen = new HashSet<>();
		for (CreateSaleRequest.Item item : request.itens()) {
			if (!seen.add(item.produtoId())) {
				throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
						"itens: produtoId repetido (" + item.produtoId() + ")");
			}
			items.add(new RequestedItem(item.produtoId(), item.quantidade().intValueExact()));
		}
		return items;
	}

	/**
	 * Associa a resposta do estoque ao pedido por {@code produtoId}, sem depender da ordem. Retorna {@code null}
	 * se a resposta não corresponder exatamente ao pedido.
	 */
	private Map<UUID, BigDecimal> matchPrices(UUID saleId, List<RequestedItem> items,
			StockContract.ReserveResponse response) {
		if (response == null || !saleId.equals(response.saleId()) || response.itens() == null
				|| response.itens().size() != items.size()) {
			log.warn("Resposta de baixa da venda {} não corresponde ao pedido", saleId);
			return null;
		}
		Map<UUID, StockContract.ReserveResponse.Item> byProduct = new HashMap<>();
		for (StockContract.ReserveResponse.Item item : response.itens()) {
			if (item == null || item.produtoId() == null || byProduct.put(item.produtoId(), item) != null) {
				log.warn("Resposta de baixa da venda {} com item inválido ou repetido", saleId);
				return null;
			}
		}
		Map<UUID, BigDecimal> prices = new LinkedHashMap<>();
		for (RequestedItem requested : items) {
			StockContract.ReserveResponse.Item returned = byProduct.get(requested.produtoId());
			if (returned == null || returned.quantidade() == null || returned.quantidade() != requested.quantidade()
					|| returned.precoUnitario() == null || returned.precoUnitario().signum() <= 0
					|| returned.precoUnitario().stripTrailingZeros().scale() > 2) {
				log.warn("Resposta de baixa da venda {} diverge do pedido para o produto {}", saleId,
						requested.produtoId());
				return null;
			}
			prices.put(requested.produtoId(), returned.precoUnitario().setScale(2));
		}
		return prices;
	}

	private BigDecimal total(List<RequestedItem> items, Map<UUID, BigDecimal> prices) {
		BigDecimal total = BigDecimal.ZERO;
		for (RequestedItem item : items) {
			total = total.add(prices.get(item.produtoId()).multiply(BigDecimal.valueOf(item.quantidade())));
		}
		return total.setScale(2);
	}

	private SaleResponse toResponse(UUID saleId, List<RequestedItem> items, Map<UUID, BigDecimal> prices,
			BigDecimal total) {
		List<SaleResponse.Item> responseItems = items.stream()
				.map(item -> new SaleResponse.Item(item.produtoId(), item.quantidade(), prices.get(item.produtoId())))
				.toList();
		return new SaleResponse(saleId, SaleStatus.CONCLUIDA, responseItems, total);
	}

	private ApiException reconciliation(UUID saleId, String code, String message) {
		return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, code, message, saleId,
				SaleStatus.PENDENTE_RECONCILIACAO, null);
	}

	private void markReconciliationQuietly(UUID saleId, String reason) {
		try {
			recorder.updateStatus(saleId, SaleStatus.PENDENTE_RECONCILIACAO, reason);
		}
		catch (RuntimeException ex) {
			log.error("Não foi possível marcar a venda {} como PENDENTE_RECONCILIACAO", saleId, ex);
		}
	}
}
