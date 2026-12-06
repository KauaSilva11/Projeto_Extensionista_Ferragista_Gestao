package br.com.ferragista.productstock.exception;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Formato comum de erros. {@code saleId} e {@code detalhes} só aparecem quando se aplicam. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
		OffsetDateTime timestamp,
		int status,
		String code,
		String message,
		String path,
		UUID saleId,
		List<StockShortage> detalhes) {
}
