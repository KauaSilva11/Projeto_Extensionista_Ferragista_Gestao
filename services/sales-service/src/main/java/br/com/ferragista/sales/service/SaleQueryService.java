package br.com.ferragista.sales.service;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.sales.dto.PageResponse;
import br.com.ferragista.sales.dto.SaleDetailResponse;
import br.com.ferragista.sales.entity.Sale;
import br.com.ferragista.sales.exception.ApiException;
import br.com.ferragista.sales.repository.SaleRepository;

/** Consulta de vendas (seção 16.1 de {@code docs/arquitetura-servicos}). Mapeia para DTOs dentro da transação. */
@Service
public class SaleQueryService {

	public static final int DEFAULT_PAGE_SIZE = 20;
	public static final int MAX_PAGE_SIZE = 100;

	/** {@code createdAt} decrescente; {@code id} desempata para manter a paginação estável. */
	private static final Sort ORDER = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final SaleRepository saleRepository;

	public SaleQueryService(SaleRepository saleRepository) {
		this.saleRepository = saleRepository;
	}

	@Transactional(readOnly = true)
	public PageResponse<SaleDetailResponse> list(int page, int size) {
		if (page < 0) {
			throw invalid("page: deve ser maior ou igual a 0");
		}
		if (size < 1 || size > MAX_PAGE_SIZE) {
			throw invalid("size: deve estar entre 1 e " + MAX_PAGE_SIZE);
		}
		Page<Sale> result = saleRepository.findAll(PageRequest.of(page, size, ORDER));
		return new PageResponse<>(result.getContent().stream().map(SaleDetailResponse::from).toList(),
				result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
	}

	@Transactional(readOnly = true)
	public SaleDetailResponse get(UUID saleId) {
		return saleRepository.findById(saleId)
				.map(SaleDetailResponse::from)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SALE_NOT_FOUND",
						"Venda não encontrada."));
	}

	private static ApiException invalid(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
	}
}
