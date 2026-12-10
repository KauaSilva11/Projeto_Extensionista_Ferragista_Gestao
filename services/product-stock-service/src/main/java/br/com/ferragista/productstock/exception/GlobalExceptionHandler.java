package br.com.ferragista.productstock.exception;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ErrorResponse> handleApi(ApiException ex, HttpServletRequest request) {
		return build(ex.getStatus(), ex.getCode(), ex.getMessage(), request, ex.getSaleId(), ex.getDetalhes());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
		String message = ex.getBindingResult().getFieldErrors().stream()
				.map(error -> error.getField() + ": " + error.getDefaultMessage())
				.sorted()
				.reduce((a, b) -> a + "; " + b)
				.orElse("Dados inválidos.");
		return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, request);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Corpo da requisição inválido.", request);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
			HttpServletRequest request) {
		return build(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", ex.getName() + ": valor inválido", request);
	}

	/** Operação concorrente com o mesmo saleId: a transação foi desfeita e o reenvio é seguro. */
	@ExceptionHandler({ DataIntegrityViolationException.class, PessimisticLockingFailureException.class })
	ResponseEntity<ErrorResponse> handleConcurrency(Exception ex, HttpServletRequest request) {
		log.warn("Conflito de concorrência em {}: {}", request.getRequestURI(), ex.getClass().getSimpleName());
		return build(HttpStatus.CONFLICT, "CONCURRENT_OPERATION",
				"A operação conflitou com outra em andamento. Tente novamente.", request);
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ErrorResponse> handleOther(Exception ex, HttpServletRequest request) {
		if (ex instanceof org.springframework.web.ErrorResponse springError) {
			HttpStatusCode status = springError.getStatusCode();
			return build(status, "HTTP_ERROR", "Requisição não pôde ser atendida.", request);
		}
		log.error("Erro inesperado em {}", request.getRequestURI(), ex);
		return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Erro inesperado.", request);
	}

	private ResponseEntity<ErrorResponse> build(HttpStatusCode status, String code, String message,
			HttpServletRequest request) {
		return build(status, code, message, request, null, null);
	}

	private ResponseEntity<ErrorResponse> build(HttpStatusCode status, String code, String message,
			HttpServletRequest request, java.util.UUID saleId, java.util.List<StockShortage> detalhes) {
		ErrorResponse body = new ErrorResponse(OffsetDateTime.now(ZoneOffset.UTC), status.value(), code, message,
				request.getRequestURI(), saleId, detalhes);
		return ResponseEntity.status(status).body(body);
	}
}
