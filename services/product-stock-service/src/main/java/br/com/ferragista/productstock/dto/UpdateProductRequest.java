package br.com.ferragista.productstock.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Atualização completa dos dados do produto. A quantidade em estoque é alterada em /api/v1/stock. */
public record UpdateProductRequest(
		@NotBlank @Size(max = 255) String name,
		@NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price) {
}
