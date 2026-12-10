package br.com.ferragista.financial.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.ferragista.financial.entity.Revenue;

public interface RevenueRepository extends JpaRepository<Revenue, UUID> {

	/**
	 * Insere a receita somente se ainda não existir uma para o {@code saleId}, de forma atômica no banco
	 * ({@code ON CONFLICT DO NOTHING} sobre a chave primária). Em chamadas concorrentes com o mesmo
	 * {@code saleId}, a segunda inserção espera a primeira terminar e não grava nada. O horário é gravado em
	 * UTC pelo próprio banco.
	 *
	 * @return 1 se gravou, 0 se já existia uma receita para o {@code saleId}
	 */
	@Modifying
	@Query(value = """
			INSERT INTO revenues (sale_id, total_amount, created_at)
			VALUES (:saleId, :totalAmount, now())
			ON CONFLICT (sale_id) DO NOTHING
			""", nativeQuery = true)
	int insertIfAbsent(@Param("saleId") UUID saleId, @Param("totalAmount") BigDecimal totalAmount);

	/** Leitura para a API pública (seção 18): uma página (sem contagem) já ordenada pelo {@link Pageable}. */
	List<Revenue> findAllBy(Pageable pageable);

	/** Receitas gravadas no intervalo de instantes {@code [from, to)}. */
	List<Revenue> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant from, Instant to);
}
