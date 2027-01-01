package com.farmsight.identity.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.farmsight.identity.support.ApiTest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SignInIT extends ApiTest {

  @Test
  void theTokenSaysWhoAndWhichRoleAndNothingPrivate() {
    var id = createUser("rahim", "MANAGER", "ACTIVE");

    var claims = claims(signIn("rahim"));

    assertThat(claims.get("sub").asString()).isEqualTo(id.toString());
    assertThat(claims.get("role").asString()).isEqualTo("MANAGER");
    assertThat(claims.get("farm_id").asString()).isEqualTo(column(id, "farm_id"));
    assertThat(claims.toString()).doesNotContain("rahim", "example.com", "0170");
  }

  @Test
  void theUsernameWorksInAnyCase() {
    createUser("rahim", "STAFF", "ACTIVE");

    trySignIn("Rahim", PASSWORD).expectStatus().isOk();
  }

  @Test
  void aWrongPasswordAndAnUnknownUserGetTheSameAnswer() {
    createUser("rahim", "STAFF", "ACTIVE");

    var wrongPassword = refusedSignIn("rahim", "not the password");
    var unknownUser = refusedSignIn("nobody", PASSWORD);

    assertThat(wrongPassword).contains("SIGN_IN_FAILED").isEqualTo(unknownUser);
  }

  @ParameterizedTest
  @ValueSource(strings = {"PENDING", "REJECTED", "BLOCKED"})
  void onlyAnActiveUserGetsAToken(String status) {
    createUser("rahim", "STAFF", status);

    trySignIn("rahim", PASSWORD)
        .expectStatus()
        .isForbidden()
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("ACCOUNT_" + status)
        .jsonPath("$.token")
        .doesNotExist();
  }

  @Test
  void theStatusOfAnAccountIsToldOnlyToSomeoneWhoKnowsThePassword() {
    createUser("rahim", "STAFF", "BLOCKED");

    assertThat(refusedSignIn("rahim", "not the password")).doesNotContain("BLOCKED");
  }

  @Test
  void aRequestWithoutATokenOrWithAChangedTokenIsRefused() {
    var parts = tokenFor("rahim", "STAFF").split("\\.");
    var claims = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
    var stronger = claims.replace("STAFF", "SUPER_ADMIN");
    var forged =
        parts[0]
            + "."
            + Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(stronger.getBytes(StandardCharsets.UTF_8))
            + "."
            + parts[2];

    get(null, "/users/me").expectStatus().isUnauthorized();
    get(forged, "/users/me").expectStatus().isUnauthorized();
  }

  @Test
  void aTokenCanBeRenewedButTheTimeOfSignInStays() {
    var first = tokenFor("rahim", "STAFF");

    var answer =
        post(first, "/auth/renew", null)
            .expectStatus()
            .isOk()
            .expectBody(Map.class)
            .returnResult()
            .getResponseBody();

    var renewed = (String) answer.get("token");
    assertThat(claims(renewed).get("auth_time")).isEqualTo(claims(first).get("auth_time"));
    get(renewed, "/users/me").expectStatus().isOk();
  }

  @Test
  void aTokenIsNeededToRenew() {
    post(null, "/auth/renew", null).expectStatus().isUnauthorized();
  }

  @Test
  void healthIsOpenAndEverythingUnknownIsClosed() {
    var token = tokenFor("admin", "SUPER_ADMIN");

    get(null, "/actuator/health").expectStatus().isOk();
    get(null, "/actuator/env").expectStatus().isUnauthorized();
    get(token, "/actuator/env").expectStatus().isForbidden();
    get(token, "/anything-else").expectStatus().isForbidden();
  }

  private String refusedSignIn(String username, String password) {
    return trySignIn(username, password)
        .expectStatus()
        .isUnauthorized()
        .expectBody(String.class)
        .returnResult()
        .getResponseBody();
  }

  private static JsonNode claims(String token) {
    return JsonMapper.shared().readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
  }
}
