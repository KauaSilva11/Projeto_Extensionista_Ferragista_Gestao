package br.com.ferragista.sales.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import br.com.ferragista.sales.dto.PageResponse;
import br.com.ferragista.sales.dto.SaleDetailResponse;
import br.com.ferragista.sales.entity.Sale;
import br.com.ferragista.sales.entity.SaleStatus;
import br.com.ferragista.sales.exception.ApiException;
import br.com.ferragista.sales.repository.SaleRepository;

class SaleQueryServiceTests {

	private final SaleRepository repository = mock(SaleRepository.class);
	private final SaleQueryService service = new SaleQueryService(repository);

	private final UUID productA = UUID.fromString("00000000-0000-0000-0000-00000000000a");
	private final UUID productB = UUID.fromString("00000000-0000-0000-0000-00000000000b");

	private Sale sale() {
		Map<UUID, Integer> quantities = new LinkedHashMap<>();
		quantities.put(productB, 3);
		quantities.put(productA, 2);
		return Sale.pending(UUID.randomUUID(), UUID.randomUUID(), quantities);
	}

	@Test
	void listUsesZeroBasedPageAndSortsByCreatedAtDescending() {
		when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(sale()),
				org.springframework.data.domain.PageRequest.of(2, 5), 11));

		PageResponse<SaleDetailResponse> response = service.list(2, 5);

		ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
		verify(repository).findAll(captor.capture());
		assertThat(captor.getValue().getPageNumber()).isEqualTo(2);
		assertThat(captor.getValue().getPageSize()).isEqualTo(5);
		Sort.Order first = captor.getValue().getSort().getOrderFor("createdAt");
		assertThat(first).isNotNull();
		assertThat(first.getDirection()).isEqualTo(Sort.Direction.DESC);
		assertThat(captor.getValue().getSort().iterator().next().getProperty()).isEqualTo("createdAt");
		assertThat(response.page()).isEqualTo(2);
		assertThat(response.size()).isEqualTo(5);
		assertThat(response.totalElements()).isEqualTo(11);
		assertThat(response.totalPages()).isEqualTo(3);
		assertThat(response.content()).hasSize(1);
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 20, 100 })
	void acceptsSizeWithinLimits(int size) {
		when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

		assertThat(service.list(0, size).content()).isEmpty();
	}

	@Test
	void rejectsInvalidPageAndSizeWith400() {
		for (int[] args : new int[][] { { -1, 20 }, { 0, 0 }, { 0, -5 }, { 0, 101 } }) {
			assertThatThrownBy(() -> service.list(args[0], args[1]))
					.isInstanceOfSatisfying(ApiException.class, ex -> {
						assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
						assertThat(ex.getCode()).isEqualTo("VALIDATION_ERROR");
					});
		}
		verifyNoInteractions(repository);
	}

	@Test
	void unconfirmedStockSaleHasNullPricesAndTotalAndItemsOrderedByProduct() {
		Sale sale = sale();
		sale.changeStatus(SaleStatus.PENDENTE_RECONCILIACAO, "STOCK_UNCONFIRMED");
		when(repository.findById(sale.getId())).thenReturn(Optional.of(sale));

		SaleDetailResponse response = service.get(sale.getId());

		assertThat(response.saleId()).isEqualTo(sale.getId());
		assertThat(response.estado()).isEqualTo(SaleStatus.PENDENTE_RECONCILIACAO);
		assertThat(response.valorTotal()).isNull();
		assertThat(response.createdAt().getOffset()).isEqualTo(java.time.ZoneOffset.UTC);
		assertThat(response.itens()).extracting(SaleDetailResponse.Item::produtoId)
				.containsExactly(productA, productB);
		assertThat(response.itens()).extracting(SaleDetailResponse.Item::precoUnitario).containsOnlyNulls();
		assertThat(response.itens()).extracting(SaleDetailResponse.Item::quantidade).containsExactly(2, 3);
	}

	@Test
	void rejectedSaleKeepsNullPrices() {
		Sale sale = sale();
		sale.changeStatus(SaleStatus.REJEITADA, "INSUFFICIENT_STOCK");
		when(repository.findById(sale.getId())).thenReturn(Optional.of(sale));

		SaleDetailResponse response = service.get(sale.getId());

		assertThat(response.estado()).isEqualTo(SaleStatus.REJEITADA);
		assertThat(response.valorTotal()).isNull();
		assertThat(response.itens()).extracting(SaleDetailResponse.Item::precoUnitario).containsOnlyNulls();
	}

	@Test
	void confirmedSaleReturnsHistoricalPricesAndTotal() {
		Sale sale = sale();
		sale.recordStockConfirmed(Map.of(productA, new BigDecimal("19.99"), productB, new BigDecimal("0.10")),
				new BigDecimal("40.28"));
		sale.changeStatus(SaleStatus.CONCLUIDA, null);
		when(repository.findById(sale.getId())).thenReturn(Optional.of(sale));

		SaleDetailResponse response = service.get(sale.getId());

		assertThat(response.estado()).isEqualTo(SaleStatus.CONCLUIDA);
		assertThat(response.valorTotal()).isEqualTo(new BigDecimal("40.28"));
		assertThat(response.itens()).extracting(SaleDetailResponse.Item::precoUnitario)
				.containsExactly(new BigDecimal("19.99"), new BigDecimal("0.10"));
	}

	@Test
	void unknownSaleReturnsSaleNotFound() {
		UUID id = UUID.randomUUID();
		when(repository.findById(id)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(id)).isInstanceOfSatisfying(ApiException.class, ex -> {
			assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
			assertThat(ex.getCode()).isEqualTo("SALE_NOT_FOUND");
		});
	}
}
