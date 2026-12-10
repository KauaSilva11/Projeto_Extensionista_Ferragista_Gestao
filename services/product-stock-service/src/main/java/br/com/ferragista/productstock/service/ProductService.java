package br.com.ferragista.productstock.service;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.productstock.dto.CreateProductRequest;
import br.com.ferragista.productstock.dto.ProductResponse;
import br.com.ferragista.productstock.dto.UpdateProductRequest;
import br.com.ferragista.productstock.entity.Product;
import br.com.ferragista.productstock.exception.ApiException;
import br.com.ferragista.productstock.repository.ProductRepository;

@Service
public class ProductService {

	private final ProductRepository productRepository;

	public ProductService(ProductRepository productRepository) {
		this.productRepository = productRepository;
	}

	@Transactional
	public ProductResponse create(CreateProductRequest request) {
		Product product = new Product(request.name(), request.price(), request.quantity());
		return ProductResponse.from(productRepository.saveAndFlush(product));
	}

	@Transactional(readOnly = true)
	public List<ProductResponse> list() {
		return productRepository.findAllByDeletedAtIsNullOrderByNameAsc().stream().map(ProductResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public ProductResponse get(UUID id) {
		return ProductResponse.from(productRepository.findByIdAndDeletedAtIsNull(id)
				.orElseThrow(() -> productNotFound(id)));
	}

	/** Bloqueia a linha para não sobrescrever uma baixa de estoque concorrente. */
	@Transactional
	public ProductResponse update(UUID id, UpdateProductRequest request) {
		Product product = productRepository.findActiveByIdForUpdate(id).orElseThrow(() -> productNotFound(id));
		product.setName(request.name());
		product.setPrice(request.price());
		return ProductResponse.from(productRepository.saveAndFlush(product));
	}

	/** Remoção lógica: preserva o histórico de baixas e a compensação de vendas já feitas. */
	@Transactional
	public void delete(UUID id) {
		Product product = productRepository.findActiveByIdForUpdate(id).orElseThrow(() -> productNotFound(id));
		product.markDeleted();
		productRepository.saveAndFlush(product);
	}

	static ApiException productNotFound(UUID id) {
		return new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Produto não encontrado: " + id);
	}
}
