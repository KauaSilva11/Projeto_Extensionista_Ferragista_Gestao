package br.com.ferragista.productstock.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import br.com.ferragista.productstock.dto.SaleCompensationResponse;
import br.com.ferragista.productstock.dto.SaleStockRequest;
import br.com.ferragista.productstock.dto.SaleStockResponse;
import br.com.ferragista.productstock.entity.Product;
import br.com.ferragista.productstock.entity.SaleStockItem;
import br.com.ferragista.productstock.entity.SaleStockOperation;
import br.com.ferragista.productstock.entity.SaleStockStatus;
import br.com.ferragista.productstock.exception.ApiException;
import br.com.ferragista.productstock.repository.ProductRepository;
import br.com.ferragista.productstock.repository.SaleStockOperationRepository;

class SaleStockServiceTests {

	private final ProductRepository productRepository = mock(ProductRepository.class);
	private final SaleStockOperationRepository operationRepository = mock(SaleStockOperationRepository.class);
	private final SaleStockService service = new SaleStockService(productRepository, operationRepository);

	private final UUID saleId = UUID.randomUUID();
	private Product hammer;
	private Product nail;

	@BeforeEach
	void setUp() {
		hammer = new Product("Martelo", new BigDecimal("30.00"), 5);
		nail = new Product("Prego", new BigDecimal("0.50"), 100);
		when(productRepository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(hammer, nail));
		when(operationRepository.saveAndFlush(any(SaleStockOperation.class))).thenAnswer(i -> i.getArgument(0));
	}

	private SaleStockRequest request(int hammerQty, int nailQty) {
		return new SaleStockRequest(saleId, List.of(
				new SaleStockRequest.Item(hammer.getId(), hammerQty),
				new SaleStockRequest.Item(nail.getId(), nailQty)));
	}

	@Test
	void reserveDecreasesStockAndReturnsCurrentPrices() {
		SaleStockResponse response = service.reserve(request(2, 10));

		assertEquals(3, hammer.getQuantity());
		assertEquals(90, nail.getQuantity());
		assertEquals(saleId, response.saleId());
		assertEquals(2, response.itens().size());
		SaleStockResponse.Item hammerItem = response.itens().stream()
				.filter(i -> i.produtoId().equals(hammer.getId())).findFirst().orElseThrow();
		assertEquals(new BigDecimal("30.00"), hammerItem.precoUnitario());
		assertEquals(2, hammerItem.quantidade());
	}

	@Test
	void insufficientItemRejectsWholeSaleWithoutDecreasingAnything() {
		ApiException ex = assertThrows(ApiException.class, () -> service.reserve(request(2, 101)));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
		assertEquals("INSUFFICIENT_STOCK", ex.getCode());
		assertEquals(saleId, ex.getSaleId());
		assertEquals(1, ex.getDetalhes().size());
		assertEquals(nail.getId(), ex.getDetalhes().get(0).produtoId());
		assertEquals(101, ex.getDetalhes().get(0).quantidadeSolicitada());
		assertEquals(100, ex.getDetalhes().get(0).quantidadeDisponivel());
		assertEquals(5, hammer.getQuantity());
		assertEquals(100, nail.getQuantity());
		verify(operationRepository, never()).saveAndFlush(any());
	}

	@Test
	void unknownOrDeletedProductReturnsNotFoundWithoutDecreasing() {
		nail.markDeleted();

		ApiException ex = assertThrows(ApiException.class, () -> service.reserve(request(1, 1)));

		assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
		assertEquals("PRODUCT_NOT_FOUND", ex.getCode());
		assertEquals(5, hammer.getQuantity());
	}

	@Test
	void duplicatedProductInRequestIsRejected() {
		SaleStockRequest duplicated = new SaleStockRequest(saleId, List.of(
				new SaleStockRequest.Item(hammer.getId(), 1),
				new SaleStockRequest.Item(hammer.getId(), 1)));

		ApiException ex = assertThrows(ApiException.class, () -> service.reserve(duplicated));

		assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
		assertEquals(5, hammer.getQuantity());
	}

	@Test
	void resendingSameSaleDoesNotDecreaseAgain() {
		SaleStockOperation done = new SaleStockOperation(saleId, List.of(
				new SaleStockItem(hammer.getId(), 2, new BigDecimal("30.00")),
				new SaleStockItem(nail.getId(), 10, new BigDecimal("0.50"))));
		when(operationRepository.findById(saleId)).thenReturn(Optional.of(done));

		SaleStockResponse response = service.reserve(request(2, 10));

		assertEquals(2, response.itens().size());
		assertEquals(5, hammer.getQuantity());
		assertEquals(100, nail.getQuantity());
		verify(operationRepository, never()).saveAndFlush(any());
	}

	@Test
	void resendingSameSaleWithDifferentItemsConflicts() {
		SaleStockOperation done = new SaleStockOperation(saleId, List.of(
				new SaleStockItem(hammer.getId(), 2, new BigDecimal("30.00")),
				new SaleStockItem(nail.getId(), 10, new BigDecimal("0.50"))));
		when(operationRepository.findById(saleId)).thenReturn(Optional.of(done));

		ApiException ex = assertThrows(ApiException.class, () -> service.reserve(request(3, 10)));

		assertEquals("SALE_ID_CONFLICT", ex.getCode());
	}

	@Test
	void compensationRestoresQuantitiesOnlyOnce() {
		SaleStockOperation done = new SaleStockOperation(saleId, List.of(
				new SaleStockItem(hammer.getId(), 2, new BigDecimal("30.00")),
				new SaleStockItem(nail.getId(), 10, new BigDecimal("0.50"))));
		hammer.decrease(2);
		nail.decrease(10);
		when(operationRepository.findBySaleIdForUpdate(saleId)).thenReturn(Optional.of(done));

		SaleCompensationResponse first = service.compensate(saleId);
		SaleCompensationResponse second = service.compensate(saleId);

		assertEquals("COMPENSADO", first.estado());
		assertEquals("COMPENSADO", second.estado());
		assertEquals(5, hammer.getQuantity());
		assertEquals(100, nail.getQuantity());
	}

	@Test
	void compensationRestoresStockOfDeletedProduct() {
		SaleStockOperation done = new SaleStockOperation(saleId, List.of(
				new SaleStockItem(hammer.getId(), 2, new BigDecimal("30.00"))));
		hammer.decrease(2);
		hammer.markDeleted();
		when(operationRepository.findBySaleIdForUpdate(saleId)).thenReturn(Optional.of(done));

		service.compensate(saleId);

		assertEquals(5, hammer.getQuantity());
	}

	@Test
	void compensationWithMissingProductFailsClearlyAndRestoresNothing() {
		UUID missingId = UUID.randomUUID();
		SaleStockOperation done = new SaleStockOperation(saleId, List.of(
				new SaleStockItem(hammer.getId(), 2, new BigDecimal("30.00")),
				new SaleStockItem(missingId, 1, new BigDecimal("1.00"))));
		hammer.decrease(2);
		when(operationRepository.findBySaleIdForUpdate(saleId)).thenReturn(Optional.of(done));

		ApiException ex = assertThrows(ApiException.class, () -> service.compensate(saleId));

		assertEquals(HttpStatus.CONFLICT, ex.getStatus());
		assertEquals("COMPENSATION_PRODUCT_MISSING", ex.getCode());
		assertEquals(saleId, ex.getSaleId());
		assertTrue(ex.getMessage().contains(missingId.toString()));
		assertEquals(3, hammer.getQuantity());
		assertEquals(SaleStockStatus.BAIXADO, done.getStatus());
		verify(operationRepository, never()).saveAndFlush(any());
	}

	@Test
	void compensationOfUnknownSaleReturnsNotFound() {
		when(operationRepository.findBySaleIdForUpdate(saleId)).thenReturn(Optional.empty());

		ApiException ex = assertThrows(ApiException.class, () -> service.compensate(saleId));

		assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
		assertEquals("SALE_STOCK_NOT_FOUND", ex.getCode());
	}
}
