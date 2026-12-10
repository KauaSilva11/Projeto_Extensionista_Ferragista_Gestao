package br.com.ferragista.productstock;

import java.util.Map;
import java.util.function.Function;

/**
 * Regras de habilitação e de segurança dos testes de integração com PostgreSQL.
 * Eles só rodam com as três variáveis definidas e apenas em banco descartável,
 * identificado pelo nome terminado em {@code _it} ou {@code _test}.
 */
final class IntegrationDatabase {

	static final String URL = "PRODUCT_STOCK_IT_DB_URL";
	static final String USERNAME = "PRODUCT_STOCK_IT_DB_USERNAME";
	static final String PASSWORD = "PRODUCT_STOCK_IT_DB_PASSWORD";

	private IntegrationDatabase() {
	}

	/** Verdadeiro somente se as três variáveis estiverem definidas e não vazias. */
	static boolean isConfigured() {
		return isConfigured(System::getenv);
	}

	static boolean isConfigured(Function<String, String> env) {
		return Map.of(URL, 0, USERNAME, 0, PASSWORD, 0).keySet().stream().allMatch(name -> {
			String value = env.apply(name);
			return value != null && !value.isBlank();
		});
	}

	/** Falha se o banco da URL não for descartável. Não abre conexão. */
	static void requireDisposable(String jdbcUrl) {
		String name = databaseName(jdbcUrl);
		if (!(name.endsWith("_it") || name.endsWith("_test"))) {
			throw new IllegalStateException("Os testes de integração gravam dados e só rodam em banco descartável "
					+ "cujo nome termine em _it ou _test. Banco informado: '" + name + "'.");
		}
	}

	static String databaseName(String jdbcUrl) {
		String path = jdbcUrl == null ? "" : jdbcUrl;
		int query = path.indexOf('?');
		if (query >= 0) {
			path = path.substring(0, query);
		}
		return path.substring(path.lastIndexOf('/') + 1);
	}
}
