package br.com.ferragista.financial.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.financial.dto.CreateRevenueRequest;
import br.com.ferragista.financial.dto.RevenueResponse;
import br.com.ferragista.financial.entity.Revenue;
import br.com.ferragista.financial.exception.ApiException;
import br.com.ferragista.financial.repository.RevenueRepository;

/** Registro idempotente de receita originada por venda (seção 17 de {@code docs/arquitetura-servicos}). */
@Service
public class RevenueService {

	private final RevenueRepository revenueRepository;

	public RevenueService(RevenueRepository revenueRepository) {
		this.revenueRepository = revenueRepository;
	}

	/**
	 * Grava a receita na primeira chamada para o {@code saleId}. A unicidade é decidida pelo banco (inserção
	 * atômica com {@code ON CONFLICT DO NOTHING} sobre a chave primária), sem checagem prévia: a receita é sempre
	 * relida depois da inserção e comparada com o pedido.
	 *
	 * @throws ApiException {@code 409 SALE_ID_CONFLICT} se já existe receita do {@code saleId} com outro valor;
	 *                      a receita existente não é alterada
	 */
	@Transactional
	public Result register(CreateRevenueRequest request) {
		boolean created = revenueRepository.insertIfAbsent(request.saleId(), request.valorTotal()) == 1;
		Revenue revenue = revenueRepository.findById(request.saleId())
				.orElseThrow(() -> new IllegalStateException("Receita " + request.saleId() + " não encontrada."));
		if (revenue.getTotalAmount().compareTo(request.valorTotal()) != 0) {
			throw new ApiException(HttpStatus.CONFLICT, "SALE_ID_CONFLICT",
					"Já existe uma receita para este saleId com valor diferente.");
		}
		return new Result(RevenueResponse.from(revenue), created);
	}

	/** {@code created} é verdadeiro somente para quem fez a primeira gravação. */
	public record Result(RevenueResponse revenue, boolean created) {
	}
}
