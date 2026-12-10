package br.com.ferragista.sales.client;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import br.com.ferragista.sales.exception.StockShortage;

/** Contrato interno com o Product/Stock (seção 15 de {@code docs/arquitetura-servicos}). */
public final class StockContract {

	private StockContract() {
	}

	/** Pedido de baixa: saleId e itens completos, sem preço. */
	public record ReserveRequest(UUID saleId, List<Item> itens) {

		public record Item(UUID produtoId, int quantidade) {
		}
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record ReserveResponse(UUID saleId, List<Item> itens) {

		@JsonIgnoreProperties(ignoreUnknown = true)
		public record Item(UUID produtoId, Integer quantidade, BigDecimal precoUnitario) {
		}
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record CompensationResponse(UUID saleId, String estado) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record ErrorBody(String code, List<StockShortage> detalhes) {
	}
}
