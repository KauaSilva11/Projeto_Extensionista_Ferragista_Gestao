package br.com.ferragista.sales.exception;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;

import br.com.ferragista.sales.entity.SaleStatus;

public class ApiException extends RuntimeException {

	private final HttpStatus status;
	private final String code;
	private final UUID saleId;
	private final SaleStatus estado;
	private final List<StockShortage> detalhes;

	public ApiException(HttpStatus status, String code, String message) {
		this(status, code, message, null, null, null);
	}

	public ApiException(HttpStatus status, String code, String message, UUID saleId, SaleStatus estado,
			List<StockShortage> detalhes) {
		super(message);
		this.status = status;
		this.code = code;
		this.saleId = saleId;
		this.estado = estado;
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

	public SaleStatus getEstado() {
		return estado;
	}

	public List<StockShortage> getDetalhes() {
		return detalhes;
	}
}
