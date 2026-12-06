package br.com.ferragista.productstock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import br.com.ferragista.productstock.dto.CreateProductRequest;
import br.com.ferragista.productstock.dto.SaleStockRequest;
import br.com.ferragista.productstock.dto.SaleStockResponse;
import br.com.ferragista.productstock.dto.UpdateProductRequest;
import br.com.ferragista.productstock.exception.ApiException;
import br.com.ferragista.productstock.service.ProductService;
import br.com.ferragista.productstock.service.SaleStockService;
import br.com.ferragista.productstock.service.StockService;

/**
 * Teste de integração opcional contra um PostgreSQL com os scripts de {@code db/} já aplicados.
 * Só roda se PRODUCT_STOCK_IT_DB_URL, PRODUCT_STOCK_IT_DB_USERNAME e PRODUCT_STOCK_IT_DB_PASSWORD
 * estiverem definidas. Grava dados: use um banco descartável, nunca o de desenvolvimento.
 */
@EnabledIfEnvironmentVariable(named = "PRODUCT_STOCK_IT_DB_URL", matches = ".+")
@SpringBootTest(properties = {
		"spring.datasource.url=${PRODUCT_STOCK_IT_DB_URL}",
		"spring.datasource.username=${PRODUCT_STOCK_IT_DB_USERNAME}",
		"spring.datasource.password=${PRODUCT_STOCK_IT_DB_PASSWORD}"
})
@ActiveProfiles("test")
class PostgresSaleStockIntegrationTests {

	@Autowired
	private ProductService productService;
	@Autowired
	private StockService stockService;
	@Autowired
	private SaleStockService saleStockService;

	private UUID newProduct(String name, String price, int quantity) {
		return productService.create(new CreateProductRequest(name, new BigDecimal(price), quantity)).id();
	}

	private SaleStockRequest sale(UUID saleId, Object... productAndQuantity) {
		var items = new java.util.ArrayList<SaleStockRequest.Item>();
		for (int i = 0; i < productAndQuantity.length; i += 2) {
			items.add(new SaleStockRequest.Item((UUID) productAndQuantity[i], (Integer) productAndQuantity[i + 1]));
		}
		return new SaleStockRequest(saleId, items);
	}

	@Test
	void reserveReplayAndCompensateFlow() {
		UUID hammer = newProduct("Martelo IT", "30.00", 5);
		UUID nail = newProduct("Prego IT", "0.50", 100);
		UUID saleId = UUID.randomUUID();

		SaleStockResponse response = saleStockService.reserve(sale(saleId, hammer, 2, nail, 10));
		assertEquals(2, response.itens().size());
		assertEquals(3, stockService.get(hammer).quantity());
		assertEquals(90, stockService.get(nail).quantity());

		// Reenvio: mesmo resultado, sem nova baixa.
		SaleStockResponse replay = saleStockService.reserve(sale(saleId, hammer, 2, nail, 10));
		assertEquals(response.itens().size(), replay.itens().size());
		assertEquals(3, stockService.get(hammer).quantity());

		assertEquals("COMPENSADO", saleStockService.compensate(saleId).estado());
		assertEquals("COMPENSADO", saleStockService.compensate(saleId).estado());
		assertEquals(5, stockService.get(hammer).quantity());
		assertEquals(100, stockService.get(nail).quantity());

		ApiException afterCompensation = assertThrows(ApiException.class,
				() -> saleStockService.reserve(sale(saleId, hammer, 2, nail, 10)));
		assertEquals("SALE_ALREADY_COMPENSATED", afterCompensation.getCode());
	}

	@Test
	void insufficientItemBlocksTheWholeSale() {
		UUID hammer = newProduct("Martelo IT2", "30.00", 5);
		UUID nail = newProduct("Prego IT2", "0.50", 10);

		ApiException ex = assertThrows(ApiException.class,
				() -> saleStockService.reserve(sale(UUID.randomUUID(), hammer, 2, nail, 11)));

		assertEquals("INSUFFICIENT_STOCK", ex.getCode());
		assertEquals(5, stockService.get(hammer).quantity());
		assertEquals(10, stockService.get(nail).quantity());
	}

	@Test
	void compensationOfDeletedProductStillRestoresStockAndEditKeepsQuantity() {
		UUID id = newProduct("Serra IT", "10.00", 4);
		UUID saleId = UUID.randomUUID();
		saleStockService.reserve(sale(saleId, id, 3));
		productService.update(id, new UpdateProductRequest("Serra IT 2", new BigDecimal("12.00")));
		assertEquals(1, productService.get(id).quantity());

		productService.delete(id);
		assertEquals("COMPENSADO", saleStockService.compensate(saleId).estado());

		ApiException ex = assertThrows(ApiException.class, () -> productService.get(id));
		assertEquals("PRODUCT_NOT_FOUND", ex.getCode());
	}

	@Test
	void concurrentSalesNeverOversell() throws Exception {
		UUID id = newProduct("Chave IT", "20.00", 5);
		ExecutorService pool = Executors.newFixedThreadPool(4);
		try {
			List<Callable<Boolean>> tasks = java.util.stream.IntStream.range(0, 4)
					.<Callable<Boolean>>mapToObj(i -> () -> {
						try {
							saleStockService.reserve(sale(UUID.randomUUID(), id, 2));
							return true;
						}
						catch (ApiException ex) {
							return false;
						}
					}).toList();
			long successes = 0;
			for (Future<Boolean> f : pool.invokeAll(tasks)) {
				if (f.get()) {
					successes++;
				}
			}
			assertEquals(2, successes);
			assertEquals(1, stockService.get(id).quantity());
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	void concurrentResendOfSameSaleBaixaUmaVez() throws Exception {
		UUID id = newProduct("Alicate IT", "15.00", 5);
		UUID saleId = UUID.randomUUID();
		ExecutorService pool = Executors.newFixedThreadPool(3);
		try {
			List<Callable<Boolean>> tasks = java.util.stream.IntStream.range(0, 3)
					.<Callable<Boolean>>mapToObj(i -> () -> {
						saleStockService.reserve(sale(saleId, id, 2));
						return true;
					}).toList();
			for (Future<Boolean> f : pool.invokeAll(tasks)) {
				f.get();
			}
			assertEquals(3, stockService.get(id).quantity());
		}
		finally {
			pool.shutdownNow();
		}
	}
}
