package com.farmsight.gateway.support;

import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

/** Runs the whole gateway and calls it over HTTP, as the web app will. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(GatewayTest.TestClock.class)
public abstract class GatewayTest {

  protected static final StubIdentity identity = new StubIdentity();
  protected static final TestTokens tokens = new TestTokens();

  private static final AtomicLong time = new AtomicLong();

  @LocalServerPort private int port;

  @DynamicPropertySource
  static void settings(DynamicPropertyRegistry registry) {
    registry.add("farmsight.identity-url", identity::url);
    registry.add("farmsight.token.public-key", tokens::publicKeyFile);
  }

  @BeforeEach
  void startFresh() {
    identity.reset();
    // Long enough for the gateway to forget everything from the test before.
    pass(Duration.ofHours(1));
  }

  /** Moves the gateway's clock, so nobody waits for 30 seconds. */
  protected static void pass(Duration duration) {
    time.addAndGet(duration.toNanos());
  }

  protected RestTestClient.RequestBodySpec request(HttpMethod method, String path) {
    return RestTestClient.bindToServer()
        .baseUrl("http://localhost:" + port)
        .build()
        .method(method)
        .uri(path);
  }

  protected RestTestClient.ResponseSpec get(String token, String path) {
    return request(HttpMethod.GET, path).header("Authorization", "Bearer " + token).exchange();
  }

  protected static int statusOf(RestTestClient.ResponseSpec response) {
    return response.returnResult().getStatus().value();
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class TestClock {

    @Bean
    @Primary
    Ticker testTicker() {
      return time::get;
    }
  }
}
