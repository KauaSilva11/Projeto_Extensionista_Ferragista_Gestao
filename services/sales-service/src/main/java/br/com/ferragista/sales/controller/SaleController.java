package br.com.ferragista.sales.controller;

import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.ferragista.sales.config.JwtAuthenticationInterceptor;
import br.com.ferragista.sales.dto.CreateSaleRequest;
import br.com.ferragista.sales.dto.PageResponse;
import br.com.ferragista.sales.dto.SaleDetailResponse;
import br.com.ferragista.sales.dto.SaleResponse;
import br.com.ferragista.sales.service.AuthenticatedUser;
import br.com.ferragista.sales.service.SaleQueryService;
import br.com.ferragista.sales.service.SaleService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/sales")
public class SaleController {

	private final SaleService saleService;
	private final SaleQueryService saleQueryService;

	public SaleController(SaleService saleService, SaleQueryService saleQueryService) {
		this.saleService = saleService;
		this.saleQueryService = saleQueryService;
	}

	@PostMapping
	public ResponseEntity<SaleResponse> create(@Valid @RequestBody CreateSaleRequest request,
			@RequestAttribute(JwtAuthenticationInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
			@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
		return ResponseEntity.status(HttpStatus.CREATED).body(saleService.create(request, authorization, user.id()));
	}

	@GetMapping
	public PageResponse<SaleDetailResponse> list(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "" + SaleQueryService.DEFAULT_PAGE_SIZE) int size) {
		return saleQueryService.list(page, size);
	}

	@GetMapping("/{saleId}")
	public SaleDetailResponse get(@PathVariable UUID saleId) {
		return saleQueryService.get(saleId);
	}
}
