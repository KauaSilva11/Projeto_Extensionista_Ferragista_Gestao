package br.com.ferragista.financial.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.ferragista.financial.dto.CreateRevenueRequest;
import br.com.ferragista.financial.dto.RevenueResponse;
import br.com.ferragista.financial.service.RevenueService;
import jakarta.validation.Valid;

/** Rota interna chamada pelo Sales Service. Não é exposta pelo Gateway. */
@RestController
@RequestMapping("/internal/financial/revenues")
public class InternalRevenueController {

	private final RevenueService revenueService;

	public InternalRevenueController(RevenueService revenueService) {
		this.revenueService = revenueService;
	}

	@PostMapping
	public ResponseEntity<RevenueResponse> register(@Valid @RequestBody CreateRevenueRequest request) {
		RevenueService.Result result = revenueService.register(request);
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.revenue());
	}
}
