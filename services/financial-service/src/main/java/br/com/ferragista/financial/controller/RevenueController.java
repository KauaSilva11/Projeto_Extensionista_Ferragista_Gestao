package br.com.ferragista.financial.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.ferragista.financial.dto.LedgerEntryRequest;
import br.com.ferragista.financial.dto.PageResponse;
import br.com.ferragista.financial.dto.RevenueView;
import br.com.ferragista.financial.service.CreationResult;
import br.com.ferragista.financial.service.LedgerRules;
import br.com.ferragista.financial.service.RevenueCatalogService;
import jakarta.validation.Valid;

/** Receitas na API pública (seção 18.3). Receitas originadas por venda são somente leitura. */
@RestController
@RequestMapping("/api/v1/financial/revenues")
public class RevenueController {

	private final RevenueCatalogService revenueService;

	public RevenueController(RevenueCatalogService revenueService) {
		this.revenueService = revenueService;
	}

	@PostMapping
	public ResponseEntity<RevenueView> create(@RequestHeader("Idempotency-Key") String idempotencyKey,
			@Valid @RequestBody LedgerEntryRequest request) {
		CreationResult<RevenueView> result = revenueService.create(LedgerRules.parseIdempotencyKey(idempotencyKey),
				request);
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.body());
	}

	@GetMapping
	public PageResponse<RevenueView> list(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "" + LedgerRules.DEFAULT_PAGE_SIZE) int size) {
		return revenueService.list(page, size);
	}

	@GetMapping("/{revenueId}")
	public RevenueView get(@PathVariable UUID revenueId) {
		return revenueService.get(revenueId);
	}

	@PutMapping("/{revenueId}")
	public RevenueView replace(@PathVariable UUID revenueId, @Valid @RequestBody LedgerEntryRequest request) {
		return revenueService.replace(revenueId, request);
	}

	@DeleteMapping("/{revenueId}")
	public ResponseEntity<Void> delete(@PathVariable UUID revenueId) {
		revenueService.delete(revenueId);
		return ResponseEntity.noContent().build();
	}
}
