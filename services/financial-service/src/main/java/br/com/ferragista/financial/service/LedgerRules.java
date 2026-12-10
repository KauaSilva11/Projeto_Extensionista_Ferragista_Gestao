package br.com.ferragista.financial.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;

import br.com.ferragista.financial.dto.LedgerEntryRequest;
import br.com.ferragista.financial.exception.ApiException;

/** Regras de validação e normalização da seção 18.2, compartilhadas entre receitas, despesas e relatórios. */
public final class LedgerRules {

	public static final int DEFAULT_PAGE_SIZE = 20;
	public static final int MAX_PAGE_SIZE = 100;
	public static final int MAX_DESCRIPTION_LENGTH = 255;

	private static final Pattern UUID_FORMAT = Pattern
			.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

	private LedgerRules() {
	}

	/** Dados já validados e normalizados de uma receita manual ou despesa. */
	public record Entry(String descricao, BigDecimal valor, LocalDate data) {
	}

	public static Entry normalize(LedgerEntryRequest request) {
		return new Entry(normalizeDescription(request.descricao()), request.valor().setScale(2),
				parseDate("data", request.data()));
	}

	/** Remove espaços das pontas; não pode ficar em branco nem passar de 255 caracteres. */
	public static String normalizeDescription(String text) {
		String trimmed = text == null ? "" : text.strip();
		if (trimmed.isEmpty()) {
			throw invalid("descricao: não pode ficar em branco");
		}
		if (trimmed.length() > MAX_DESCRIPTION_LENGTH) {
			throw invalid("descricao: deve ter no máximo " + MAX_DESCRIPTION_LENGTH + " caracteres");
		}
		return trimmed;
	}

	/** Data de calendário {@code AAAA-MM-DD} que exista no calendário (por exemplo, 2026-02-30 é inválida). */
	public static LocalDate parseDate(String field, String text) {
		if (text == null) {
			throw invalid(field + ": é obrigatório");
		}
		try {
			return LocalDate.parse(text);
		}
		catch (DateTimeParseException ex) {
			throw invalid(field + ": data inválida, use o formato AAAA-MM-DD");
		}
	}

	/** Chave de idempotência: UUID no formato canônico. */
	public static UUID parseIdempotencyKey(String text) {
		if (text == null || !UUID_FORMAT.matcher(text.strip()).matches()) {
			throw invalid("Idempotency-Key: deve ser um UUID");
		}
		return UUID.fromString(text.strip());
	}

	public static void validatePage(int page, int size) {
		if (page < 0) {
			throw invalid("page: deve ser maior ou igual a 0");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw invalid("size: deve estar entre 1 e " + MAX_PAGE_SIZE);
		}
	}

	public static ApiException invalid(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
	}
}
