package br.com.ferragista.productstock.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.productstock.dto.SaleCompensationResponse;
import br.com.ferragista.productstock.dto.SaleStockRequest;
import br.com.ferragista.productstock.dto.SaleStockResponse;
import br.com.ferragista.productstock.entity.Product;
import br.com.ferragista.productstock.entity.SaleStockItem;
import br.com.ferragista.productstock.entity.SaleStockOperation;
import br.com.ferragista.productstock.entity.SaleStockStatus;
import br.com.ferragista.productstock.exception.ApiException;
import br.com.ferragista.productstock.exception.StockShortage;
import br.com.ferragista.productstock.repository.ProductRepository;
import br.com.ferragista.productstock.repository.SaleStockOperationRepository;

/**
 * Baixa de estoque e compensação de uma venda, ambas idempotentes por saleId.
 * A baixa é tudo ou nada: se um item não tiver estoque suficiente, nenhum é baixado.
 */
@Service
public class SaleStockService {

	private final ProductRepository productRepository;
	private final SaleStockOperationRepository operationRepository;

	public SaleStockService(ProductRepository productRepository, SaleStockOperationRepository operationRepository) {
		this.productRepository = productRepository;
		this.operationRepository = operationRepository;
	}

	@Transactional
	public SaleStockResponse reserve(SaleStockRequest request) {
		UUID saleId = request.saleId();
		Map<UUID, Integer> requested = toRequestedMap(request);

		// Bloqueia os produtos em ordem de id antes de qualquer leitura de estoque.
		Map<UUID, Product> products = productRepository.findAllByIdForUpdate(requested.keySet()).stream()
				.collect(Collectors.toMap(Product::getId, Function.identity()));

		SaleStockOperation existing = operationRepository.findById(saleId).orElse(null);
		if (existing != null) {
			return replay(existing, requested);
		}

		List<UUID> missing = requested.keySet().stream()
				.filter(id -> !products.containsKey(id) || products.get(id).isDeleted()).toList();
		if (!missing.isEmpty()) {
			throw new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND",
					"Produto não encontrado: " + missing.get(0), saleId, null);
		}

		List<StockShortage> shortages = new ArrayList<>();
		requested.forEach((id, quantity) -> {
			int available = products.get(id).getQuantity();
			if (quantity > available) {
				shortages.add(new StockShortage(id, quantity, available));
			}
		});
		if (!shortages.isEmpty()) {
			throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
					"Não há estoque suficiente para concluir a venda.", saleId, shortages);
		}

		List<SaleStockItem> items = new ArrayList<>();
		requested.forEach((id, quantity) -> {
			Product product = products.get(id);
			product.decrease(quantity);
			items.add(new SaleStockItem(id, quantity, product.getPrice()));
		});
		productRepository.saveAll(products.values());
		SaleStockOperation operation = operationRepository.saveAndFlush(new SaleStockOperation(saleId, items));
		return SaleStockResponse.from(operation);
	}

	@Transactional
	public SaleCompensationResponse compensate(UUID saleId) {
		SaleStockOperation operation = operationRepository.findBySaleIdForUpdate(saleId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SALE_STOCK_NOT_FOUND",
						"Não há baixa de estoque registrada para a venda.", saleId, null));
		if (operation.getStatus() == SaleStockStatus.COMPENSADO) {
			return SaleCompensationResponse.from(operation);
		}

		Set<UUID> ids = new HashSet<>();
		operation.getItems().forEach(item -> ids.add(item.getProductId()));
		Map<UUID, Product> products = productRepository.findAllByIdForUpdate(ids).stream()
				.collect(Collectors.toMap(Product::getId, Function.identity()));
		// Confere todos os produtos antes de repor qualquer quantidade: a compensação é tudo ou nada.
		for (SaleStockItem item : operation.getItems()) {
			if (!products.containsKey(item.getProductId())) {
				throw new ApiException(HttpStatus.CONFLICT, "COMPENSATION_PRODUCT_MISSING",
						"Não foi possível compensar: produto da baixa não encontrado: " + item.getProductId()
								+ ". Nenhuma quantidade foi reposta; requer verificação manual.",
						saleId, null);
			}
		}
		for (SaleStockItem item : operation.getItems()) {
			products.get(item.getProductId()).increase(item.getQuantity());
		}
		operation.markCompensated();
		productRepository.saveAll(products.values());
		return SaleCompensationResponse.from(operationRepository.saveAndFlush(operation));
	}

	/** Reenvio do mesmo saleId: devolve a baixa já feita, sem baixar de novo. */
	private SaleStockResponse replay(SaleStockOperation existing, Map<UUID, Integer> requested) {
		Map<UUID, Integer> stored = existing.getItems().stream()
				.collect(Collectors.toMap(SaleStockItem::getProductId, SaleStockItem::getQuantity));
		if (!stored.equals(requested)) {
			throw new ApiException(HttpStatus.CONFLICT, "SALE_ID_CONFLICT",
					"O saleId já foi usado com itens diferentes.", existing.getSaleId(), null);
		}
		if (existing.getStatus() == SaleStockStatus.COMPENSADO) {
			throw new ApiException(HttpStatus.CONFLICT, "SALE_ALREADY_COMPENSATED",
					"A baixa desta venda já foi compensada.", existing.getSaleId(), null);
		}
		return SaleStockResponse.from(existing);
	}

	private static Map<UUID, Integer> toRequestedMap(SaleStockRequest request) {
		Map<UUID, Integer> requested = new TreeMap<>();
		for (SaleStockRequest.Item item : request.itens()) {
			if (requested.put(item.produtoId(), item.quantidade()) != null) {
				throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
						"itens: produtoId repetido: " + item.produtoId(), request.saleId(), null);
			}
		}
		return requested;
	}
}
