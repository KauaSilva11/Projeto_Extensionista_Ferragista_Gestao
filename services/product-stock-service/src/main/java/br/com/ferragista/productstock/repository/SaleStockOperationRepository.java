package br.com.ferragista.productstock.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.ferragista.productstock.entity.SaleStockOperation;
import jakarta.persistence.LockModeType;

public interface SaleStockOperationRepository extends JpaRepository<SaleStockOperation, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from SaleStockOperation o where o.saleId = :saleId")
	Optional<SaleStockOperation> findBySaleIdForUpdate(@Param("saleId") UUID saleId);
}
