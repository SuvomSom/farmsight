package com.farmsight.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.farmsight.gateway.support.GatewayTest;
import com.farmsight.gateway.support.TestTokens;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class TokenCheckTest extends GatewayTest {

  @Test
  void withoutATokenNothingReachesTheService() {
    request(HttpMethod.GET, "/users")
        .exchange()
        .expectStatus()
        .isUnauthorized()
        .expectHeader()
        .valueEquals("WWW-Authenticate", "Bearer")
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("SIGN_IN_NEEDED");

    assertThat(identity.received()).isEmpty();
  }

  @Test
  void aForgedExpiredOrForeignTokenIsRefusedWithoutAskingIdentity() {
    get(new TestTokens().owner(), "/users").expectStatus().isUnauthorized();
    get(tokens.expired(), "/users").expectStatus().isUnauthorized();
    get(tokens.fromAnotherIssuer(), "/users").expectStatus().isUnauthorized();
    get("not-a-token", "/users").expectStatus().isUnauthorized();

    assertThat(identity.questions()).isZero();
    assertThat(identity.received()).isEmpty();
  }

  @Test
  void theServiceReceivesTheTokenSoItCanCheckTheRoleItself() {
    var token = tokens.owner();

    get(token, "/users").expectStatus().isOk();

    assertThat(identity.received().getFirst().header("Authorization"))
        .containsExactly("Bearer " + token);
  }

  @Test
  void aBlockedUserIsStoppedWithinThirtySeconds() {
    var token = tokens.owner();
    get(token, "/users").expectStatus().isOk();
    identity.answerAboutUserWith(401);

    pass(Duration.ofSeconds(29));
    get(token, "/users").expectStatus().isOk();
    assertThat(identity.questions()).isEqualTo(1);

    pass(Duration.ofSeconds(1));
    get(token, "/users")
        .expectStatus()
        .isUnauthorized()
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("SIGN_IN_NEEDED");
  }

  @Test
  void aTokenWithAnOldRoleIsStoppedWithinThirtySeconds() {
    var token = tokens.owner();
    get(token, "/users").expectStatus().isOk();
    identity.userHasRole("STAFF");

    pass(Duration.ofSeconds(30));

    get(token, "/users").expectStatus().isUnauthorized();
  }

  @Test
  void aNewSignInWorksAtOnceAfterARefusal() {
    identity.answerAboutUserWith(401);
    get(tokens.owner(), "/users").expectStatus().isUnauthorized();
    identity.answerAboutUserWith(200);

    get(tokens.owner(), "/users").expectStatus().isOk();
  }

  @Test
  void whenIdentityCantAnswerNobodyGetsThroughAndNothingIsRemembered() {
    var token = tokens.owner();
    identity.answerAboutUserWith(500);

    get(token, "/users")
        .expectStatus()
        .isEqualTo(503)
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("SERVICE_UNAVAILABLE");
    assertThat(identity.received()).isEmpty();

    identity.answerAboutUserWith(200);
    get(token, "/users").expectStatus().isOk();
  }

  @Test
  void requestsAtTheSameMomentAskIdentityOnlyOnce() throws Exception {
    var token = tokens.owner();
    var start = new CyclicBarrier(8);
    var answers = new ArrayList<Future<Integer>>();

    try (var threads = Executors.newFixedThreadPool(8)) {
      for (int i = 0; i < 8; i++) {
        answers.add(
            threads.submit(() -> {
              start.await();
              return statusOf(get(token, "/users"));
            }));
      }
      for (var answer : answers) {
        assertThat(answer.get()).isEqualTo(200);
      }
    }

    assertThat(identity.questions()).isEqualTo(1);
  }
}
