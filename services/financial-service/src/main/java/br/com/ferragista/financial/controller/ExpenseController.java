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

import br.com.ferragista.financial.dto.ExpenseView;
import br.com.ferragista.financial.dto.LedgerEntryRequest;
import br.com.ferragista.financial.dto.PageResponse;
import br.com.ferragista.financial.dto.PaymentRequest;
import br.com.ferragista.financial.service.CreationResult;
import br.com.ferragista.financial.service.ExpenseService;
import br.com.ferragista.financial.service.LedgerRules;
import jakarta.validation.Valid;

/** Despesas na API pública (seção 18.4). */
@RestController
@RequestMapping("/api/v1/financial/expenses")
public class ExpenseController {

	private final ExpenseService expenseService;

	public ExpenseController(ExpenseService expenseService) {
		this.expenseService = expenseService;
	}

	@PostMapping
	public ResponseEntity<ExpenseView> create(@RequestHeader("Idempotency-Key") String idempotencyKey,
			@Valid @RequestBody LedgerEntryRequest request) {
		CreationResult<ExpenseView> result = expenseService.create(LedgerRules.parseIdempotencyKey(idempotencyKey),
				request);
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.body());
	}

	@GetMapping
	public PageResponse<ExpenseView> list(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "" + LedgerRules.DEFAULT_PAGE_SIZE) int size) {
		return expenseService.list(page, size);
	}

	@GetMapping("/{expenseId}")
	public ExpenseView get(@PathVariable UUID expenseId) {
		return expenseService.get(expenseId);
	}

	@PutMapping("/{expenseId}")
	public ExpenseView replace(@PathVariable UUID expenseId, @Valid @RequestBody LedgerEntryRequest request) {
		return expenseService.replace(expenseId, request);
	}

	@DeleteMapping("/{expenseId}")
	public ResponseEntity<Void> delete(@PathVariable UUID expenseId) {
		expenseService.delete(expenseId);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{expenseId}/payment")
	public ExpenseView pay(@PathVariable UUID expenseId, @Valid @RequestBody PaymentRequest request) {
		return expenseService.pay(expenseId, request);
	}
}
