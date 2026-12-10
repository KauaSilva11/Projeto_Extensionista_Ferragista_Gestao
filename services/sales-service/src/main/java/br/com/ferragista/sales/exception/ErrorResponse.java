package br.com.ferragista.sales.exception;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

import br.com.ferragista.sales.entity.SaleStatus;

/** Formato comum de erros. {@code saleId}, {@code estado} e {@code detalhes} só aparecem quando se aplicam. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
		OffsetDateTime timestamp,
		int status,
		String code,
		String message,
		String path,
		UUID saleId,
		SaleStatus estado,
		List<StockShortage> detalhes) {
}
