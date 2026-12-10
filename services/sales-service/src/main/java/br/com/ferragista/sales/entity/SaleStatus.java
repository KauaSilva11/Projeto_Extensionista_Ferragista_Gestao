package br.com.ferragista.sales.entity;

/** Estados da venda definidos na arquitetura (seção 10). */
public enum SaleStatus {
	PENDENTE,
	CONCLUIDA,
	CANCELADA,
	REJEITADA,
	PENDENTE_RECONCILIACAO;

	/** Estados dos quais o fluxo automático não sai mais. */
	public boolean isFinal() {
		return this == CONCLUIDA || this == CANCELADA || this == REJEITADA;
	}
}
