package br.com.ferragista.financial.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.financial.dto.LedgerEntryRequest;
import br.com.ferragista.financial.dto.PageResponse;
import br.com.ferragista.financial.dto.RevenueView;
import br.com.ferragista.financial.entity.ManualRevenue;
import br.com.ferragista.financial.exception.ApiException;
import br.com.ferragista.financial.repository.ManualRevenueRepository;
import br.com.ferragista.financial.repository.RevenueRepository;

/**
 * API pública de receitas (seção 18.3): receitas manuais (criar, substituir, remover) e consulta unificada com as
 * receitas originadas por venda, que são somente leitura aqui.
 */
@Service
public class RevenueCatalogService {

	private static final Logger log = LoggerFactory.getLogger(RevenueCatalogService.class);

	private static final Sort MANUAL_ORDER = Sort.by(Sort.Order.desc("revenueDate"), Sort.Order.desc("createdAt"),
			Sort.Order.desc("id"));

	/** Para receitas de venda, a data (São Paulo) acompanha {@code createdAt}, então esta ordem coincide com a global. */
	private static final Sort SALE_ORDER = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("saleId"));

	private static final Comparator<RevenueView> VIEW_ORDER = Comparator.comparing(RevenueView::data)
			.thenComparing(view -> view.createdAt().toInstant())
			.thenComparing(RevenueView::revenueId)
			.reversed();

	private final ManualRevenueRepository manualRepository;
	private final RevenueRepository saleRepository;

	public RevenueCatalogService(ManualRevenueRepository manualRepository, RevenueRepository saleRepository) {
		this.manualRepository = manualRepository;
		this.saleRepository = saleRepository;
	}

	/**
	 * Cria a receita manual. A chave é gravada junto com o lançamento, na mesma operação atômica, e a unicidade
	 * vem da restrição do banco: não há checagem prévia. Se a chave já existe, compara com os dados originais.
	 */
	public CreationResult<RevenueView> create(UUID idempotencyKey, LedgerEntryRequest request) {
		LedgerRules.Entry entry = LedgerRules.normalize(request);
		ManualRevenue revenue = ManualRevenue.create(idempotencyKey, entry.descricao(), entry.valor(), entry.data());
		try {
			return new CreationResult<>(RevenueView.from(manualRepository.saveAndFlush(revenue)), true);
		}
		catch (DataIntegrityViolationException ex) {
			ManualRevenue existing = manualRepository.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> ex);
			if (!existing.matchesOriginal(entry.descricao(), entry.valor(), entry.data())) {
				log.warn("Idempotency-Key de receita reutilizada com dados diferentes");
				throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_CONFLICT",
						"A Idempotency-Key já foi usada com dados diferentes.");
			}
			return new CreationResult<>(RevenueView.from(existing), false);
		}
	}

	@Transactional(readOnly = true)
	public PageResponse<RevenueView> list(int page, int size) {
		LedgerRules.validatePage(page, size);
		long total = manualRepository.count() + saleRepository.count();
		long offset = (long) page * size;
		int totalPages = (int) ((total + size - 1) / size);
		if (offset >= total) {
			return new PageResponse<>(List.of(), page, size, total, totalPages);
		}
		// Cada fonte já vem ordenada pela mesma chave; as primeiras offset+size linhas de cada uma bastam
		// para montar a página global.
		int limit = Math.toIntExact(offset + size);
		List<RevenueView> manual = manualRepository.findAllBy(PageRequest.of(0, limit, MANUAL_ORDER)).stream()
				.map(RevenueView::from).toList();
		List<RevenueView> sales = saleRepository.findAllBy(PageRequest.of(0, limit, SALE_ORDER)).stream()
				.map(RevenueView::from).toList();
		List<RevenueView> merged = merge(manual, sales, limit);
		int from = (int) offset;
		int to = Math.min(merged.size(), from + size);
		return new PageResponse<>(from >= to ? List.of() : merged.subList(from, to), page, size, total, totalPages);
	}

	@Transactional(readOnly = true)
	public RevenueView get(UUID revenueId) {
		Optional<ManualRevenue> manual = manualRepository.findById(revenueId);
		if (manual.isPresent()) {
			return RevenueView.from(manual.get());
		}
		return saleRepository.findById(revenueId).map(RevenueView::from).orElseThrow(this::notFound);
	}

	@Transactional
	public RevenueView replace(UUID revenueId, LedgerEntryRequest request) {
		LedgerRules.Entry entry = LedgerRules.normalize(request);
		ManualRevenue revenue = findManualForUpdate(revenueId);
		revenue.replace(entry.descricao(), entry.valor(), entry.data());
		return RevenueView.from(revenue);
	}

	@Transactional
	public void delete(UUID revenueId) {
		manualRepository.delete(findManualForUpdate(revenueId));
	}

	/** Receita manual para alterar. Receita de venda é somente leitura (409); id desconhecido é 404. */
	private ManualRevenue findManualForUpdate(UUID revenueId) {
		Optional<ManualRevenue> manual = manualRepository.findByIdForUpdate(revenueId);
		if (manual.isPresent()) {
			return manual.get();
		}
		if (saleRepository.existsById(revenueId)) {
			throw new ApiException(HttpStatus.CONFLICT, "REVENUE_READ_ONLY",
					"A receita originada por venda é somente leitura.");
		}
		throw notFound();
	}

	private ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "REVENUE_NOT_FOUND", "Receita não encontrada.");
	}

	private static List<RevenueView> merge(List<RevenueView> a, List<RevenueView> b, int limit) {
		List<RevenueView> merged = new ArrayList<>(Math.min(limit, a.size() + b.size()));
		int i = 0;
		int j = 0;
		while (merged.size() < limit && (i < a.size() || j < b.size())) {
			boolean takeA = j >= b.size() || (i < a.size() && VIEW_ORDER.compare(a.get(i), b.get(j)) <= 0);
			merged.add(takeA ? a.get(i++) : b.get(j++));
		}
		return merged;
	}
}
