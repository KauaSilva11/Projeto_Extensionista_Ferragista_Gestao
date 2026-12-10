package br.com.ferragista.financial.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.ferragista.financial.dto.DatedAmount;
import br.com.ferragista.financial.entity.Expense;
import br.com.ferragista.financial.entity.ExpenseStatus;
import jakarta.persistence.LockModeType;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

	Optional<Expense> findByIdempotencyKey(UUID idempotencyKey);

	/** Bloqueia a linha até o fim da transação, para serializar edições, pagamentos e remoções concorrentes. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from Expense e where e.id = :id")
	Optional<Expense> findByIdForUpdate(@Param("id") UUID id);

	/** Valor e data de pagamento das despesas no estado informado cuja data de pagamento está no período. */
	@Query("select new br.com.ferragista.financial.dto.DatedAmount(e.paymentDate, e.amount) "
			+ "from Expense e where e.status = :status and e.paymentDate >= :start and e.paymentDate <= :end")
	List<DatedAmount> findAmountsByStatusAndPaymentDateBetween(@Param("status") ExpenseStatus status,
			@Param("start") LocalDate start, @Param("end") LocalDate end);
}
