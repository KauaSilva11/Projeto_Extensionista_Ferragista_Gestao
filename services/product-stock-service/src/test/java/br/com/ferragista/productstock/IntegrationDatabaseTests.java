package br.com.ferragista.productstock;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class IntegrationDatabaseTests {

	private static Map<String, String> allVariables() {
		Map<String, String> env = new HashMap<>();
		env.put(IntegrationDatabase.URL, "jdbc:postgresql://localhost:5432/ferragista_estoque_it");
		env.put(IntegrationDatabase.USERNAME, "user");
		env.put(IntegrationDatabase.PASSWORD, "secret");
		return env;
	}

	@Test
	void enabledOnlyWhenAllThreeVariablesAreDefined() {
		assertTrue(IntegrationDatabase.isConfigured(allVariables()::get));

		for (String missing : new String[] { IntegrationDatabase.URL, IntegrationDatabase.USERNAME,
				IntegrationDatabase.PASSWORD }) {
			Map<String, String> env = allVariables();
			env.remove(missing);
			assertFalse(IntegrationDatabase.isConfigured(env::get), "sem " + missing);

			env.put(missing, "  ");
			assertFalse(IntegrationDatabase.isConfigured(env::get), "em branco " + missing);
		}
	}

	@Test
	void acceptsOnlyDisposableDatabaseNames() {
		assertDoesNotThrow(() -> IntegrationDatabase
				.requireDisposable("jdbc:postgresql://localhost:5432/ferragista_estoque_it"));
		assertDoesNotThrow(() -> IntegrationDatabase
				.requireDisposable("jdbc:postgresql://localhost:5432/ferragista_estoque_test?ssl=false"));

		assertThrows(IllegalStateException.class, () -> IntegrationDatabase
				.requireDisposable("jdbc:postgresql://localhost:5432/ferragista_estoque"));
		assertThrows(IllegalStateException.class, () -> IntegrationDatabase
				.requireDisposable("jdbc:postgresql://localhost:5432/ferragista_estoque?x=_it"));
		assertThrows(IllegalStateException.class, () -> IntegrationDatabase.requireDisposable(null));
	}

	@Test
	void extractsDatabaseNameFromUrl() {
		assertEquals("ferragista_estoque_it",
				IntegrationDatabase.databaseName("jdbc:postgresql://h:5432/ferragista_estoque_it?a=b"));
	}
}
