package br.com.ferragista.productstock.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.ferragista.productstock.entity.Product;
import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, UUID> {

	List<Product> findAllByDeletedAtIsNullOrderByNameAsc();

	Optional<Product> findByIdAndDeletedAtIsNull(UUID id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Product p where p.id = :id and p.deletedAt is null")
	Optional<Product> findActiveByIdForUpdate(@Param("id") UUID id);

	/** Bloqueia as linhas em ordem de id (evita deadlock). Inclui produtos removidos. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Product p where p.id in :ids order by p.id")
	List<Product> findAllByIdForUpdate(@Param("ids") Collection<UUID> ids);
}
