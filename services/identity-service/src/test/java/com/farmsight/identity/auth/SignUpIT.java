package com.farmsight.identity.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.farmsight.identity.support.ApiTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;

class SignUpIT extends ApiTest {

  @Test
  void aNewAccountWaitsForApproval() {
    post(null, "/auth/sign-up", form())
        .expectStatus()
        .isCreated()
        .expectBody()
        .jsonPath("$.username")
        .isEqualTo("rahim")
        .jsonPath("$.requestedRole")
        .isEqualTo("INVESTOR")
        .jsonPath("$.status")
        .isEqualTo("PENDING")
        .jsonPath("$.role")
        .isEmpty();
  }

  @Test
  void onlyAHashOfThePasswordIsSavedAndNothingAboutItIsReturned() {
    var answer =
        post(null, "/auth/sign-up", form())
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

    var saved = jdbc.sql("SELECT password_hash FROM users").query(String.class).single();
    assertThat(saved).startsWith("{bcrypt}").doesNotContain(PASSWORD);
    assertThat(answer).doesNotContainIgnoringCase("password").doesNotContain(saved);
  }

  @Test
  void nobodyCanApplyToBeASuperAdmin() {
    post(null, "/auth/sign-up", form("requestedRole", "SUPER_ADMIN"))
        .expectStatus()
        .isBadRequest()
        .expectBody()
        .jsonPath("$.fields.requestedRole")
        .exists();

    assertThat(users()).isZero();
  }

  @Test
  void theDatabaseAlsoRefusesAnApplicationToBeASuperAdmin() {
    createUser("rahim", "INVESTOR", "PENDING");

    assertThatThrownBy(() -> jdbc.sql("UPDATE users SET requested_role = 'SUPER_ADMIN'").update())
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @ParameterizedTest
  @CsvSource({
    "username, no spaces",
    "username, ab",
    "fullName, ''",
    "email, not-an-address",
    "phone, 12ab",
    "password, short",
    "password, rahim-rahim",
    "requestedRole, "
  })
  void saysWhichFieldIsWrong(String field, String value) {
    post(null, "/auth/sign-up", form(field, value))
        .expectStatus()
        .isBadRequest()
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("INVALID_FIELDS")
        .jsonPath("$.fields." + field)
        .exists();

    assertThat(users()).isZero();
  }

  @Test
  void refusesAPasswordThatBcryptWouldCutOff() {
    // 30 Bangla letters are 90 bytes, and bcrypt reads only the first 72.
    post(null, "/auth/sign-up", form("password", "ক".repeat(30))).expectStatus().isBadRequest();
  }

  @Test
  void refusesARoleThatDoesNotExist() {
    post(null, "/auth/sign-up", form("requestedRole", "KING")).expectStatus().isBadRequest();
  }

  @ParameterizedTest
  @CsvSource({"RAHIM, other@example.com, USERNAME_TAKEN", "karim, Rahim@Example.com, EMAIL_TAKEN"})
  void aUsernameAndAnEmailBelongToOnePersonInAnyCase(String username, String email, String code) {
    post(null, "/auth/sign-up", form()).expectStatus().isCreated();
    var second = form("username", username);
    second.put("email", email);

    post(null, "/auth/sign-up", second)
        .expectStatus()
        .isEqualTo(409)
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo(code);
  }

  @Test
  void twoPeopleAskingForTheSameUsernameAtTheSameMomentGetOneAccount() throws Exception {
    var second = form("email", "second@example.com");

    var results =
        simultaneously(
            () -> statusOf(post(null, "/auth/sign-up", form())),
            () -> statusOf(post(null, "/auth/sign-up", second)));

    assertThat(results).containsExactlyInAnyOrder(201, 409);
    assertThat(users()).isEqualTo(1);
  }

  private long users() {
    return jdbc.sql("SELECT count(*) FROM users").query(Long.class).single();
  }

  private static Map<String, String> form(String field, String value) {
    var form = form();
    form.put(field, value);
    return form;
  }

  private static Map<String, String> form() {
    return new HashMap<>(
        Map.of(
            "username", "rahim",
            "fullName", "Rahim Sample",
            "email", "rahim@example.com",
            "phone", "+8801700000000",
            "password", PASSWORD,
            "requestedRole", "INVESTOR"));
  }
}
