package br.com.ferragista.productstock.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import br.com.ferragista.productstock.dto.CreateProductRequest;
import br.com.ferragista.productstock.dto.ProductResponse;
import br.com.ferragista.productstock.dto.StockResponse;
import br.com.ferragista.productstock.dto.UpdateProductRequest;
import br.com.ferragista.productstock.dto.UpdateStockRequest;
import br.com.ferragista.productstock.entity.Product;
import br.com.ferragista.productstock.exception.ApiException;
import br.com.ferragista.productstock.repository.ProductRepository;

class ProductServiceTests {

	private final ProductRepository repository = mock(ProductRepository.class);
	private final ProductService productService = new ProductService(repository);
	private final StockService stockService = new StockService(repository);

	@Test
	void createStoresProductWithInitialQuantity() {
		when(repository.saveAndFlush(any(Product.class))).thenAnswer(i -> i.getArgument(0));

		ProductResponse response = productService.create(new CreateProductRequest(" Serra ", new BigDecimal("89.9"), 4));

		assertEquals("Serra", response.name());
		assertEquals(new BigDecimal("89.90"), response.price());
		assertEquals(4, response.quantity());
	}

	@Test
	void updateChangesNameAndPriceButKeepsQuantity() {
		Product product = new Product("Serra", new BigDecimal("10.00"), 4);
		when(repository.findActiveByIdForUpdate(product.getId())).thenReturn(Optional.of(product));
		when(repository.saveAndFlush(any(Product.class))).thenAnswer(i -> i.getArgument(0));

		ProductResponse response = productService.update(product.getId(),
				new UpdateProductRequest("Serra Circular", new BigDecimal("12.00")));

		assertEquals("Serra Circular", response.name());
		assertEquals(new BigDecimal("12.00"), response.price());
		assertEquals(4, response.quantity());
	}

	@Test
	void deleteIsLogicalAndMissingProductReturnsNotFound() {
		Product product = new Product("Serra", new BigDecimal("10.00"), 4);
		when(repository.findActiveByIdForUpdate(product.getId())).thenReturn(Optional.of(product));

		productService.delete(product.getId());

		assertEquals(true, product.isDeleted());
		UUID unknown = UUID.randomUUID();
		when(repository.findByIdAndDeletedAtIsNull(unknown)).thenReturn(Optional.empty());
		ApiException ex = assertThrows(ApiException.class, () -> productService.get(unknown));
		assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
		assertEquals("PRODUCT_NOT_FOUND", ex.getCode());
	}

	@Test
	void stockUpdateSetsAbsoluteQuantity() {
		Product product = new Product("Serra", new BigDecimal("10.00"), 4);
		when(repository.findActiveByIdForUpdate(product.getId())).thenReturn(Optional.of(product));
		when(repository.saveAndFlush(any(Product.class))).thenAnswer(i -> i.getArgument(0));

		StockResponse response = stockService.update(product.getId(), new UpdateStockRequest(0));

		assertEquals(0, response.quantity());
	}
}
