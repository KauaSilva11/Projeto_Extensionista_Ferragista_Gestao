package br.com.ferragista.productstock.exception;

import java.util.UUID;

/** Item sem estoque suficiente, no formato de {@code detalhes} definido na arquitetura. */
public record StockShortage(UUID produtoId, int quantidadeSolicitada, int quantidadeDisponivel) {
}
