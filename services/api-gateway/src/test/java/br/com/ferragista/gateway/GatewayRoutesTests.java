package br.com.ferragista.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;

@SpringBootTest(properties = {
		"AUTH_SERVICE_URL=http://auth.test:9001",
		"PRODUCT_STOCK_SERVICE_URL=http://stock.test:9002",
		"SALES_SERVICE_URL=http://sales.test:9003",
		"FINANCIAL_SERVICE_URL=http://financial.test:9004"
})
class GatewayRoutesTests {

	@Autowired
	private RouteLocator routeLocator;

	@Test
	void routesUseUrlsFromEnvironment() {
		List<Route> routes = routeLocator.getRoutes().collectList().block();

		Map<String, String> uris = Map.of(
				"auth-service", "http://auth.test:9001",
				"product-stock-service", "http://stock.test:9002",
				"sales-service", "http://sales.test:9003",
				"financial-service", "http://financial.test:9004");

		assertThat(routes).hasSize(uris.size());
		routes.forEach(route -> assertThat(route.getUri().toString()).isEqualTo(uris.get(route.getId())));
	}

	@Test
	void doesNotExposeInternalRoutes() {
		List<Route> routes = routeLocator.getRoutes().collectList().block();

		assertThat(routes).noneMatch(route -> route.getPredicate().toString().contains("/internal"));
	}
}
