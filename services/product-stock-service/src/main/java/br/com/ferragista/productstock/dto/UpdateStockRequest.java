package br.com.ferragista.productstock.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Define a quantidade disponível em estoque (valor absoluto, não negativo). */
public record UpdateStockRequest(@NotNull @Min(0) Integer quantity) {
}
