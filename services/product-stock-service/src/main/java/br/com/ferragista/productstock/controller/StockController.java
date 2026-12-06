package br.com.ferragista.productstock.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.ferragista.productstock.dto.StockResponse;
import br.com.ferragista.productstock.dto.UpdateStockRequest;
import br.com.ferragista.productstock.service.StockService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/stock")
public class StockController {

	private final StockService stockService;

	public StockController(StockService stockService) {
		this.stockService = stockService;
	}

	@GetMapping
	public List<StockResponse> list() {
		return stockService.list();
	}

	@GetMapping("/{productId}")
	public StockResponse get(@PathVariable UUID productId) {
		return stockService.get(productId);
	}

	@PutMapping("/{productId}")
	public StockResponse update(@PathVariable UUID productId, @Valid @RequestBody UpdateStockRequest request) {
		return stockService.update(productId, request);
	}
}
