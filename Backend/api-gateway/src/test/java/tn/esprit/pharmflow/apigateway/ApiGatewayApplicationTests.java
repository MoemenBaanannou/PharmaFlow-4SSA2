package tn.esprit.pharmflow.apigateway;

import java.time.Duration;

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

	@LocalServerPort
	private int gatewayPort;

	@DynamicPropertySource
	static void registerUserService(DynamicPropertyRegistry properties) {
		properties.add("spring.cloud.discovery.client.simple.instances.user-service[0].uri",
				() -> "http://127.0.0.1:" + USER_SERVICE.port());
	}

	@AfterAll
	static void stopUserService() {
		USER_SERVICE.disposeNow();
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
	void acceptsAngularPreflightRequests() {
		gateway().options().uri("/api/users/42")
				.header(HttpHeaders.ORIGIN, "http://localhost:4200")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.AUTHORIZATION)
				.exchange()
				.expectStatus().isOk()
				.expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200");
	}

	private WebTestClient gateway() {
		return WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + gatewayPort).build();
	}
}
