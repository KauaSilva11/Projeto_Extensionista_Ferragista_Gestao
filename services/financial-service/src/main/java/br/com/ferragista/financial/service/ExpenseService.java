package br.com.ferragista.financial.service;

import java.time.LocalDate;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.financial.dto.ExpenseView;
import br.com.ferragista.financial.dto.LedgerEntryRequest;
import br.com.ferragista.financial.dto.PageResponse;
import br.com.ferragista.financial.dto.PaymentRequest;
import br.com.ferragista.financial.entity.Expense;
import br.com.ferragista.financial.entity.ExpenseStatus;
import br.com.ferragista.financial.exception.ApiException;
import br.com.ferragista.financial.repository.ExpenseRepository;

/** API pública de despesas (seção 18.4): CRUD, pagamento e criação idempotente. */
@Service
public class ExpenseService {

	private static final Logger log = LoggerFactory.getLogger(ExpenseService.class);

	private static final Sort ORDER = Sort.by(Sort.Order.desc("expenseDate"), Sort.Order.desc("createdAt"),
			Sort.Order.desc("id"));

	private final ExpenseRepository expenseRepository;

	public ExpenseService(ExpenseRepository expenseRepository) {
		this.expenseRepository = expenseRepository;
	}

	/**
	 * Cria a despesa {@code PENDENTE}. A chave é gravada junto com o lançamento, na mesma operação atômica, e a
	 * unicidade vem da restrição do banco: não há checagem prévia. Se a chave já existe, compara com os dados
	 * originais e devolve a representação atual da despesa (mesmo que editada ou paga depois).
	 */
	public CreationResult<ExpenseView> create(UUID idempotencyKey, LedgerEntryRequest request) {
		LedgerRules.Entry entry = LedgerRules.normalize(request);
		Expense expense = Expense.create(idempotencyKey, entry.descricao(), entry.valor(), entry.data());
		try {
			return new CreationResult<>(ExpenseView.from(expenseRepository.saveAndFlush(expense)), true);
		}
		catch (DataIntegrityViolationException ex) {
			Expense existing = expenseRepository.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> ex);
			if (!existing.matchesOriginal(entry.descricao(), entry.valor(), entry.data())) {
				log.warn("Idempotency-Key de despesa reutilizada com dados diferentes");
				throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_CONFLICT",
						"A Idempotency-Key já foi usada com dados diferentes.");
			}
			return new CreationResult<>(ExpenseView.from(existing), false);
		}
	}

	@Transactional(readOnly = true)
	public PageResponse<ExpenseView> list(int page, int size) {
		LedgerRules.validatePage(page, size);
		var result = expenseRepository.findAll(PageRequest.of(page, size, ORDER));
		return new PageResponse<>(result.getContent().stream().map(ExpenseView::from).toList(), result.getNumber(),
				result.getSize(), result.getTotalElements(), result.getTotalPages());
	}

	@Transactional(readOnly = true)
	public ExpenseView get(UUID expenseId) {
		return expenseRepository.findById(expenseId).map(ExpenseView::from).orElseThrow(this::notFound);
	}

	/** Substitui descrição, valor e data. Permitido também para despesa paga; não altera estado nem pagamento. */
	@Transactional
	public ExpenseView replace(UUID expenseId, LedgerEntryRequest request) {
		LedgerRules.Entry entry = LedgerRules.normalize(request);
		Expense expense = expenseRepository.findByIdForUpdate(expenseId).orElseThrow(this::notFound);
		expense.replace(entry.descricao(), entry.valor(), entry.data());
		return ExpenseView.from(expense);
	}

	/** Remoção física, permitida também para despesa paga. A chave de idempotência é liberada. */
	@Transactional
	public void delete(UUID expenseId) {
		expenseRepository.delete(expenseRepository.findByIdForUpdate(expenseId).orElseThrow(this::notFound));
	}

	/**
	 * Registra o pagamento. Repetir com a mesma data devolve a despesa sem alterá-la; com data diferente é
	 * {@code 409 EXPENSE_ALREADY_PAID}. A data de pagamento pode ser anterior à data da despesa.
	 */
	@Transactional
	public ExpenseView pay(UUID expenseId, PaymentRequest request) {
		LocalDate paymentDate = LedgerRules.parseDate("dataPagamento", request.dataPagamento());
		Expense expense = expenseRepository.findByIdForUpdate(expenseId).orElseThrow(this::notFound);
		if (expense.getStatus() == ExpenseStatus.PAGA) {
			if (!paymentDate.equals(expense.getPaymentDate())) {
				throw new ApiException(HttpStatus.CONFLICT, "EXPENSE_ALREADY_PAID",
						"A despesa já foi paga com outra data de pagamento.");
			}
			return ExpenseView.from(expense);
		}
		expense.markPaid(paymentDate);
		return ExpenseView.from(expense);
	}

	private ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "EXPENSE_NOT_FOUND", "Despesa não encontrada.");
	}
}
