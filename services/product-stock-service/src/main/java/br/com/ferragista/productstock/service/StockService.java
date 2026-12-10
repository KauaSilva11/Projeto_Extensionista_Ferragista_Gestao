package br.com.ferragista.productstock.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.productstock.dto.StockResponse;
import br.com.ferragista.productstock.dto.UpdateStockRequest;
import br.com.ferragista.productstock.entity.Product;
import br.com.ferragista.productstock.repository.ProductRepository;

@Service
public class StockService {

	private final ProductRepository productRepository;

	public StockService(ProductRepository productRepository) {
		this.productRepository = productRepository;
	}

	@Transactional(readOnly = true)
	public List<StockResponse> list() {
		return productRepository.findAllByDeletedAtIsNullOrderByNameAsc().stream().map(StockResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public StockResponse get(UUID productId) {
		return StockResponse.from(productRepository.findByIdAndDeletedAtIsNull(productId)
				.orElseThrow(() -> ProductService.productNotFound(productId)));
	}

	@Transactional
	public StockResponse update(UUID productId, UpdateStockRequest request) {
		Product product = productRepository.findActiveByIdForUpdate(productId)
				.orElseThrow(() -> ProductService.productNotFound(productId));
		product.setQuantity(request.quantity());
		return StockResponse.from(productRepository.saveAndFlush(product));
	}
}
