package com.farmsight.gateway.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.farmsight.gateway.support.GatewayTest;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

/** The limits are the real ones from application.yml. */
class RateLimitTest extends GatewayTest {

  // Addresses reserved for examples. No real computer has them.
  private static final String PHONE = "203.0.113.7";
  private static final String LAPTOP = "198.51.100.4";

  @Test
  void theEleventhSignInFromOneAddressWaitsForAMinute() {
    useUpTheForms();

    request(HttpMethod.POST, "/auth/sign-in")
        .header("X-Forwarded-For", PHONE)
        .exchange()
        .expectStatus()
        .isEqualTo(429)
        .expectHeader()
        .valueEquals("Retry-After", "60")
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("TOO_MANY_REQUESTS");
    assertThat(identity.received()).hasSize(10);

    pass(Duration.ofMinutes(1));
    assertThat(post(PHONE, "/auth/sign-in")).isEqualTo(200);
  }

  @Test
  void theFormsShareOneLimit() {
    useUpTheForms();

    assertThat(post(PHONE, "/auth/password-reset/confirm")).isEqualTo(429);
  }

  @Test
  void anotherAddressIsNotAffected() {
    useUpTheForms();

    assertThat(post(LAPTOP, "/auth/sign-in")).isEqualTo(200);
  }

  @Test
  void anInventedAddressDoesNotHelp() {
    useUpTheForms();

    // The visitor sent the first address. The public entry point added the second, real one.
    assertThat(post(LAPTOP + ", " + PHONE, "/auth/sign-in")).isEqualTo(429);
  }

  @Test
  void aTokenDoesNotAllowMoreSignIns() {
    useUpTheForms();

    request(HttpMethod.POST, "/auth/sign-in")
        .header("X-Forwarded-For", PHONE)
        .header("Authorization", "Bearer " + tokens.owner())
        .exchange()
        .expectStatus()
        .isEqualTo(429);
  }

  @Test
  void eachSignedInUserHasTheirOwnLimit() {
    var busy = tokens.owner();
    for (int i = 0; i < 300; i++) {
      get(busy, "/users").expectStatus().isOk();
    }

    get(busy, "/users").expectStatus().isEqualTo(429);
    get(tokens.owner(), "/users").expectStatus().isOk();
  }

  private void useUpTheForms() {
    for (int i = 0; i < 10; i++) {
      assertThat(post(PHONE, "/auth/sign-in")).isEqualTo(200);
    }
  }

  private int post(String address, String path) {
    return statusOf(request(HttpMethod.POST, path).header("X-Forwarded-For", address).exchange());
  }
}
