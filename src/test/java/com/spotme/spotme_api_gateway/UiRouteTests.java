package com.spotme.spotme_api_gateway;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UiRouteTests {

	private static final DisposableServer upstream = HttpServer.create()
			.host("127.0.0.1")
			.port(0)
			.handle((request, response) -> response.sendString(
					reactor.core.publisher.Mono.just("upstream: " + request.uri())))
			.bindNow();

	@LocalServerPort
	private int port;

	@DynamicPropertySource
	static void upstreamUrls(DynamicPropertyRegistry registry) {
		registry.add("UI_SVC_URL", () -> "http://127.0.0.1:" + upstream.port());
		registry.add("AUTH_SVC_URL", () -> "http://127.0.0.1:" + upstream.port());
	}

	@AfterAll
	static void stopUpstream() {
		upstream.disposeNow();
	}

	@Test
	void forwardsRootAndUnmatchedUiPaths() {
		client().get().uri("/").exchange()
				.expectStatus().isOk()
				.expectBody(String.class).isEqualTo("upstream: /");
		client().get().uri("/assets/app.js?v=1").exchange()
				.expectStatus().isOk()
				.expectBody(String.class).isEqualTo("upstream: /assets/app.js?v=1");
		client().get().uri("/dashboard").exchange()
				.expectStatus().isOk()
				.expectBody(String.class).isEqualTo("upstream: /dashboard");
	}

	@Test
	void existingApiRoutesTakePrecedence() {
		client().get().uri("/api/auth/login").exchange()
				.expectStatus().isOk()
				.expectBody(String.class).isEqualTo("upstream: /api/v1/auth/login");
	}

	@Test
	void swaggerResourcesAreNotForwardedToUi() {
		client().get().uri("/swagger-ui/index.html").exchange()
				.expectBody(String.class)
				.value(body -> assertThat(body).doesNotStartWith("upstream: "));
	}

	private WebTestClient client() {
		return WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
	}
}
