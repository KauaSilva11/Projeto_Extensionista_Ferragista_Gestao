package br.com.ferragista.sales.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.ferragista.sales.dto.RequestedItem;
import br.com.ferragista.sales.entity.Sale;
import br.com.ferragista.sales.entity.SaleStatus;
import br.com.ferragista.sales.repository.SaleRepository;

/**
 * Persistência do fluxo de venda. Cada método é uma transação curta e independente: a venda precisa ficar
 * gravada antes de qualquer chamada HTTP, e nenhuma transação de banco fica aberta durante as chamadas.
 */
@Service
public class SaleRecorder {

	private final SaleRepository saleRepository;

	public SaleRecorder(SaleRepository saleRepository) {
		this.saleRepository = saleRepository;
	}

	@Transactional
	public void createPending(UUID saleId, UUID createdBy, List<RequestedItem> items) {
		Map<UUID, Integer> quantities = new LinkedHashMap<>();
		items.forEach(item -> quantities.put(item.produtoId(), item.quantidade()));
		saleRepository.save(Sale.pending(saleId, createdBy, quantities));
	}

	@Transactional
	public void recordStockConfirmed(UUID saleId, Map<UUID, BigDecimal> unitPrices, BigDecimal total) {
		find(saleId).recordStockConfirmed(unitPrices, total);
	}

	@Transactional
	public void updateStatus(UUID saleId, SaleStatus status, String reason) {
		find(saleId).changeStatus(status, reason);
	}

	private Sale find(UUID saleId) {
		return saleRepository.findById(saleId)
				.orElseThrow(() -> new IllegalStateException("Venda " + saleId + " não encontrada."));
	}
}
