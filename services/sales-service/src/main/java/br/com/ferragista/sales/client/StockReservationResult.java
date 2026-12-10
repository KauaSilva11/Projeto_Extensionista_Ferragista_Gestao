package br.com.ferragista.sales.client;

import java.util.List;

import br.com.ferragista.sales.exception.StockShortage;

/** Resultado classificado da chamada de baixa de estoque. */
public sealed interface StockReservationResult {

	/** Baixa confirmada (200), com os itens e preços devolvidos pelo estoque. */
	record Confirmed(StockContract.ReserveResponse response) implements StockReservationResult {
	}

	/** {@code 409 INSUFFICIENT_STOCK}: nada foi baixado. */
	record InsufficientStock(List<StockShortage> detalhes) implements StockReservationResult {
	}

	/** {@code 404 PRODUCT_NOT_FOUND}: nada foi baixado. */
	record ProductNotFound() implements StockReservationResult {
	}

	/**
	 * Resultado sem confirmação (timeout, falha de comunicação, 5xx, {@code CONCURRENT_OPERATION}, resposta
	 * inesperada). {@code retryable} indica se vale uma retentativa técnica com o mesmo saleId e itens.
	 */
	record Unconfirmed(boolean retryable, String reason) implements StockReservationResult {
	}
}
