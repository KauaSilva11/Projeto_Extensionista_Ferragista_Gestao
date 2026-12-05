package br.com.ferragista.auth.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UserTests {

	@Test
	void newUserHasIdNormalizedEmailAndIsActive() {
		User user = new User("  Maria ", "  Maria@Ferragista.COM ", "hash", UserRole.FUNCIONARIO);

		assertNotNull(user.getId());
		assertEquals("Maria", user.getName());
		assertEquals("maria@ferragista.com", user.getEmail());
		assertEquals("hash", user.getPasswordHash());
		assertEquals(UserRole.FUNCIONARIO, user.getRole());
		assertTrue(user.isActive());
	}

	@Test
	void prePersistSetsTimestampsAndNormalizesEmail() {
		User user = new User("Joao", "joao@ferragista.com", "hash", UserRole.PROPRIETARIO);
		user.setEmail("JOAO@Ferragista.com");

		user.onCreate();

		assertNotNull(user.getCreatedAt());
		assertEquals(user.getCreatedAt(), user.getUpdatedAt());
		assertEquals("joao@ferragista.com", user.getEmail());
	}
}
