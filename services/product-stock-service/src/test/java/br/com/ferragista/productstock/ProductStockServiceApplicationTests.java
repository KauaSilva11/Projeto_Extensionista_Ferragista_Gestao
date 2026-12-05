package br.com.ferragista.productstock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"DB_URL=jdbc:postgresql://localhost:5432/ferragista_estoque",
		"DB_USERNAME=test",
		"DB_PASSWORD=test",
		"spring.datasource.hikari.initialization-fail-timeout=-1",
		"spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
		"spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false"
})
class ProductStockServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
