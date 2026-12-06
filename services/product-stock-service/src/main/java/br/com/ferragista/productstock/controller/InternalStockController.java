package br.com.ferragista.productstock.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.ferragista.productstock.dto.SaleCompensationResponse;
import br.com.ferragista.productstock.dto.SaleStockRequest;
import br.com.ferragista.productstock.dto.SaleStockResponse;
import br.com.ferragista.productstock.service.SaleStockService;
import jakarta.validation.Valid;

/** Rotas internas chamadas pelo Sales Service. Não são expostas pelo Gateway. */
@RestController
@RequestMapping("/internal/stock/sales")
public class InternalStockController {

	private final SaleStockService saleStockService;

	public InternalStockController(SaleStockService saleStockService) {
		this.saleStockService = saleStockService;
	}

	@PostMapping
	public SaleStockResponse reserve(@Valid @RequestBody SaleStockRequest request) {
		return saleStockService.reserve(request);
	}

	@PostMapping("/{saleId}/compensation")
	public SaleCompensationResponse compensate(@PathVariable UUID saleId) {
		return saleStockService.compensate(saleId);
	}
}
