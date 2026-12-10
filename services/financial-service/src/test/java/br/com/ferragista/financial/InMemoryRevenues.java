package br.com.ferragista.financial;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import br.com.ferragista.financial.entity.Revenue;
import br.com.ferragista.financial.repository.RevenueRepository;

/**
 * Repositório em memória que imita a semântica do banco: {@code insertIfAbsent} é atômico por chave, como o
 * {@code INSERT ... ON CONFLICT DO NOTHING} sobre a chave primária. Não substitui um teste com PostgreSQL.
 */
public final class InMemoryRevenues {

	private InMemoryRevenues() {
	}

	public static RevenueRepository repository(ConcurrentHashMap<UUID, Revenue> store) {
		RevenueRepository repository = mock(RevenueRepository.class);
		when(repository.insertIfAbsent(any(UUID.class), any(BigDecimal.class))).thenAnswer(invocation -> {
			UUID saleId = invocation.getArgument(0);
			BigDecimal amount = invocation.getArgument(1);
			return store.putIfAbsent(saleId, new Revenue(saleId, amount.setScale(2), Instant.now())) == null ? 1 : 0;
		});
		when(repository.findById(any(UUID.class)))
				.thenAnswer(invocation -> Optional.ofNullable(store.get(invocation.<UUID>getArgument(0))));
		return repository;
	}

	public static RevenueRepository repository() {
		return repository(new ConcurrentHashMap<>());
	}
}
