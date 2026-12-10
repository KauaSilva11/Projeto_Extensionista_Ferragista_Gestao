package br.com.ferragista.financial.exception;

import java.time.OffsetDateTime;

/** Formato comum de erros, sem stack trace nem detalhes internos. */
public record ErrorResponse(OffsetDateTime timestamp, int status, String code, String message, String path) {
}
