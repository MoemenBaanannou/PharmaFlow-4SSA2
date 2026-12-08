package tn.esprit.pharmflow.apigateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "eureka.client.enabled=false")
class ApiGatewayApplicationTests {

	private static final DisposableServer USER_SERVICE = HttpServer.create()
			.host("127.0.0.1")
			.port(0)
			.handle((request, response) -> response.sendString(Mono.just(
					request.uri() + " " + request.requestHeaders().get(HttpHeaders.AUTHORIZATION))))
			.bindNow(Duration.ofSeconds(5));

	private static final DisposableServer EMERGENCY_SERVICE = HttpServer.create()
			.host("127.0.0.1")
			.port(0)
			.handle((request, response) -> request.uri().equals("/v3/api-docs")
					? response.header(HttpHeaders.CONTENT_TYPE, "application/json").sendString(Mono.just(spec("Emergency")))
					: response.sendString(Mono.just(request.uri() + " " + request.requestHeaders().get(HttpHeaders.COOKIE))))
			.bindNow(Duration.ofSeconds(5));

	private static final DisposableServer SUPPLIER_SERVICE = docsService("Supplier");
	private static final DisposableServer ORDER_SERVICE = docsService("Order");

	@LocalServerPort
	private int gatewayPort;

	@DynamicPropertySource
	static void registerUserService(DynamicPropertyRegistry properties) {
		properties.add("spring.cloud.discovery.client.simple.instances.user-service[0].uri",
				() -> "http://127.0.0.1:" + USER_SERVICE.port());
		properties.add("spring.cloud.discovery.client.simple.instances.emergency-service[0].uri",
				() -> "http://127.0.0.1:" + EMERGENCY_SERVICE.port());
		properties.add("spring.cloud.discovery.client.simple.instances.supplier-service[0].uri",
				() -> "http://127.0.0.1:" + SUPPLIER_SERVICE.port());
		properties.add("spring.cloud.discovery.client.simple.instances.order-service[0].uri",
				() -> "http://127.0.0.1:" + ORDER_SERVICE.port());
	}

	@AfterAll
	static void stopUserService() {
		USER_SERVICE.disposeNow();
		EMERGENCY_SERVICE.disposeNow();
		SUPPLIER_SERVICE.disposeNow();
		ORDER_SERVICE.disposeNow();
	}

	@Test
	void forwardsApiPathQueryAndAuthorizationToTheDiscoveredService() {
		gateway().get().uri("/api/users/42?active=true")
				.header(HttpHeaders.AUTHORIZATION, "Bearer test-token")
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class).isEqualTo("/api/users/42?active=true Bearer test-token");
	}

	@Test
	void routesProposalAcceptanceToEmergencyWithItsSessionCookie() {
		String path = "/api/users/pharmacists/emergencies/10/proposals/22/accept";
		String cookie = "PHARMFLOW_ADMIN_SESSION=sample-session";
		gateway().put().uri(path).header(HttpHeaders.COOKIE, cookie)
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class).isEqualTo(path + " " + cookie);
	}

	@Test
	void acceptsAngularPreflightRequests() {
		gateway().options().uri("/api/users/42")
				.header(HttpHeaders.ORIGIN, "http://localhost:4200")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.AUTHORIZATION)
				.exchange()
				.expectStatus().isOk()
				.expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200");
	}

	@Test
	void servesSwaggerWithOpenApiDocumentsFromEachService() {
		var gateway = gateway();
		gateway.get().uri("/swagger-ui/index.html").exchange()
				.expectStatus().isOk().expectBody(String.class)
				.value(html -> assertThat(html).contains("Swagger UI"));
		gateway.get().uri("/v3/api-docs/swagger-config").exchange()
				.expectStatus().isOk().expectBody()
				.jsonPath("$.urls").isArray()
				.jsonPath("$.urls[?(@.name == 'Emergency')].url").isEqualTo("/api-docs/emergency")
				.jsonPath("$.urls[?(@.name == 'Supplier')].url").isEqualTo("/api-docs/supplier")
				.jsonPath("$.urls[?(@.name == 'Order')].url").isEqualTo("/api-docs/order")
				.jsonPath("$['urls.primaryName']").isEqualTo("Emergency");

		for (String label : List.of("Emergency", "Supplier", "Order")) {
			String path = "/api-docs/" + label.toLowerCase(Locale.ROOT);
			gateway.get().uri(path).exchange().expectStatus().isOk().expectBody()
					.jsonPath("$.info.title").isEqualTo(label);
		}
	}

	private static DisposableServer docsService(String label) {
		return HttpServer.create().host("127.0.0.1").port(0)
				.route(routes -> routes.get("/v3/api-docs", (request, response) ->
						response.header(HttpHeaders.CONTENT_TYPE, "application/json").sendString(Mono.just(spec(label)))))
				.bindNow(Duration.ofSeconds(5));
	}

	private static String spec(String label) {
		return """
				{"openapi":"3.1.0","info":{"title":"%s","version":"v1"},"paths":{}}
				""".formatted(label);
	}

	private WebTestClient gateway() {
		return WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + gatewayPort).build();
	}
}
