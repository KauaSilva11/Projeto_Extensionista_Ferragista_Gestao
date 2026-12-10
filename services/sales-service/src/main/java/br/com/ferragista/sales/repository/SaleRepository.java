package br.com.ferragista.sales.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.ferragista.sales.entity.Sale;

public interface SaleRepository extends JpaRepository<Sale, UUID> {
}
