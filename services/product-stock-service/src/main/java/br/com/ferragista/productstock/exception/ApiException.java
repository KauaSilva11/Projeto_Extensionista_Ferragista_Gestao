package br.com.ferragista.productstock.exception;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

	private final HttpStatus status;
	private final String code;
	private final UUID saleId;
	private final List<StockShortage> detalhes;

	public ApiException(HttpStatus status, String code, String message) {
		this(status, code, message, null, null);
	}

	public ApiException(HttpStatus status, String code, String message, UUID saleId, List<StockShortage> detalhes) {
		super(message);
		this.status = status;
		this.code = code;
		this.saleId = saleId;
		this.detalhes = detalhes;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCode() {
		return code;
	}

	public UUID getSaleId() {
		return saleId;
	}

	public List<StockShortage> getDetalhes() {
		return detalhes;
	}
}
