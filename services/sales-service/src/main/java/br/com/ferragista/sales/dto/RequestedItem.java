package br.com.ferragista.sales.dto;

import java.util.UUID;

/** Item já validado do pedido de venda. */
public record RequestedItem(UUID produtoId, int quantidade) {
}
