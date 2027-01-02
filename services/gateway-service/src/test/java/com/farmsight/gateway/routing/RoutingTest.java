package com.farmsight.gateway.routing;

import static org.assertj.core.api.Assertions.assertThat;

import com.farmsight.gateway.support.GatewayTest;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;

class RoutingTest extends GatewayTest {

  private static final String REQUEST_ID = "X-Request-ID";

  @Test
  void aRequestReachesTheServiceUnchanged() {
    request(HttpMethod.POST, "/auth/sign-up?from=phone")
        .contentType(MediaType.APPLICATION_JSON)
        .body("{\"username\":\"rahim\"}")
        .exchange()
        .expectStatus()
        .isOk();

    var received = identity.received().getFirst();
    assertThat(received.method()).isEqualTo("POST");
    assertThat(received.path()).isEqualTo("/auth/sign-up?from=phone");
    assertThat(received.body()).asString().isEqualTo("{\"username\":\"rahim\"}");
  }

  @ParameterizedTest
  @ValueSource(strings = {"/auth/renew", "/users/photo", "/demo/reset"})
  void everyIdentityAddressHasARoute(String path) {
    request(HttpMethod.POST, path)
        .header("Authorization", "Bearer " + tokens.owner())
        .exchange()
        .expectStatus()
        .isOk();
  }

  @Test
  void aPhotoArrivesComplete() {
    var photo = new byte[1_500_000];
    new Random(1).nextBytes(photo);
    var form = new LinkedMultiValueMap<String, Object>();
    form.add(
        "photo",
        new ByteArrayResource(photo) {
          @Override
          public String getFilename() {
            return "me.png";
          }
        });

    request(HttpMethod.PUT, "/users/photo")
        .header("Authorization", "Bearer " + tokens.owner())
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(form)
        .exchange()
        .expectStatus()
        .isOk();

    assertThat(identity.received().getFirst().body()).containsSequence(photo);
  }

  @Test
  void aRefusalFromTheServiceComesBackUnchanged() {
    identity.answerWith(409);

    request(HttpMethod.POST, "/auth/sign-up")
        .exchange()
        .expectStatus()
        .isEqualTo(409)
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("FROM_IDENTITY");
  }

  @Test
  void anAddressWithoutAServiceIsNotFound() {
    get(tokens.owner(), "/nothing-here").expectStatus().isNotFound();
  }

  @Test
  void aCrashedServiceIsReportedAsUnavailable() {
    identity.crash();

    request(HttpMethod.POST, "/auth/sign-in")
        .exchange()
        .expectStatus()
        .isEqualTo(503)
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("SERVICE_UNAVAILABLE");
  }

  @Test
  void theRequestIdIsPassedOnAndReturnedOnce() {
    var answer =
        request(HttpMethod.POST, "/auth/sign-in").header(REQUEST_ID, "phone-42").exchange();

    assertThat(identity.received().getFirst().header(REQUEST_ID)).containsExactly("phone-42");
    assertThat(answer.returnResult().getResponseHeaders().get(REQUEST_ID))
        .containsExactly("phone-42");
  }

  @Test
  void aRequestWithoutAnIdGetsOneThatTheServiceSeesToo() {
    var answer = request(HttpMethod.POST, "/auth/sign-in").exchange();

    var id = answer.returnResult().getResponseHeaders().getFirst(REQUEST_ID);
    assertThat(id).hasSize(36);
    assertThat(identity.received().getFirst().header(REQUEST_ID)).containsExactly(id);
  }

  @Test
  void healthCanBeCheckedWithoutSigningIn() {
    request(HttpMethod.GET, "/actuator/health").exchange().expectStatus().isOk();
  }
}
