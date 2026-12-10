package br.com.ferragista.financial.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.ferragista.financial.dto.DatedAmount;
import br.com.ferragista.financial.entity.ManualRevenue;
import jakarta.persistence.LockModeType;

public interface ManualRevenueRepository extends JpaRepository<ManualRevenue, UUID> {

	/** Uma página (sem contagem) já ordenada pelo {@link Pageable}. */
	List<ManualRevenue> findAllBy(Pageable pageable);

	Optional<ManualRevenue> findByIdempotencyKey(UUID idempotencyKey);

	/** Bloqueia a linha até o fim da transação, para serializar edições e remoções concorrentes. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from ManualRevenue r where r.id = :id")
	Optional<ManualRevenue> findByIdForUpdate(@Param("id") UUID id);

	@Query("select new br.com.ferragista.financial.dto.DatedAmount(r.revenueDate, r.amount) "
			+ "from ManualRevenue r where r.revenueDate >= :start and r.revenueDate <= :end")
	List<DatedAmount> findAmountsBetween(@Param("start") LocalDate start, @Param("end") LocalDate end);
}
