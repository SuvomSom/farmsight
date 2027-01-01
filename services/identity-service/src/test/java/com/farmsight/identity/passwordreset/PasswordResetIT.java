package com.farmsight.identity.passwordreset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.farmsight.identity.support.ApiTest;
import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

class PasswordResetIT extends ApiTest {

  private static final String NEW_PASSWORD = "a completely new one";

  /** The mail server keeps the emails of earlier tests, so every test has its own user. */
  private final String username = "user-" + UUID.randomUUID().toString().substring(0, 8);

  private UUID id;

  @BeforeEach
  void createUser() {
    id = createUser(username, "INVESTOR", "ACTIVE");
  }

  @Test
  void theCodeFromTheEmailSetsANewPassword() {
    askForCode();

    confirm(mailbox.waitForCode(emailOf(username)), NEW_PASSWORD).expectStatus().isNoContent();

    trySignIn(username, NEW_PASSWORD).expectStatus().isOk();
    trySignIn(username, PASSWORD).expectStatus().isUnauthorized();
  }

  @Test
  void aNewPasswordEndsEverySession() {
    var token = signIn(username);
    askForCode();

    confirm(mailbox.waitForCode(emailOf(username)), NEW_PASSWORD).expectStatus().isNoContent();

    get(token, "/users/me").expectStatus().isUnauthorized();
    post(token, "/auth/renew", null).expectStatus().isUnauthorized();
  }

  @Test
  void aCodeWorksOnce() {
    askForCode();
    var code = mailbox.waitForCode(emailOf(username));
    confirm(code, NEW_PASSWORD).expectStatus().isNoContent();

    refused(confirm(code, "yet another password"));
  }

  @Test
  void aCodeExpires() {
    askForCode();
    var code = mailbox.waitForCode(emailOf(username));
    jdbc.sql("UPDATE password_reset_codes SET expires_at = now() - interval '1 second'").update();

    refused(confirm(code, NEW_PASSWORD));
  }

  @Test
  void fiveWrongGuessesMakeTheCodeUseless() {
    askForCode();
    var code = mailbox.waitForCode(emailOf(username));
    for (int i = 0; i < 5; i++) {
      refused(confirm(wrong(code), NEW_PASSWORD));
    }

    refused(confirm(code, NEW_PASSWORD));
  }

  @Test
  void guessesAtTheSameMomentCantPassTheLimit() throws Exception {
    askForCode();
    var wrong = wrong(mailbox.waitForCode(emailOf(username)));
    Callable<Integer> guess = () -> statusOf(confirm(wrong, NEW_PASSWORD));

    simultaneously(Collections.nCopies(12, guess));

    // Only a guess that was compared with the code is counted.
    assertThat(
            jdbc.sql("SELECT failed_attempts FROM password_reset_codes")
                .query(Integer.class)
                .single())
        .isEqualTo(5);
  }

  @Test
  void aNewerCodeReplacesTheOlderOne() {
    askForCode();
    var older = mailbox.waitForCode(emailOf(username));
    askForCode();
    var newer = mailbox.waitForCodes(emailOf(username), 2).getFirst();

    refused(confirm(older, NEW_PASSWORD));
    confirm(newer, NEW_PASSWORD).expectStatus().isNoContent();
  }

  @Test
  void nobodyGetsMoreThanThreeCodesAnHour() {
    for (int i = 1; i <= 3; i++) {
      askForCode();
      mailbox.waitForCodes(emailOf(username), i);
    }

    askForCode();

    staysAt(emailOf(username), 3);
  }

  @Test
  void anUnknownAddressGetsTheSameAnswerButNoEmail() {
    var unknown = "nobody-" + username + "@example.com";

    post(null, "/auth/password-reset", Map.of("email", unknown)).expectStatus().isAccepted();

    staysAt(unknown, 0);
    refused(confirm(unknown, "12345678", NEW_PASSWORD));
  }

  @ParameterizedTest
  @ValueSource(strings = {"BLOCKED", "REJECTED"})
  void someoneWithoutAccessGetsNoCode(String status) {
    var other = status.toLowerCase() + "-" + username;
    createUser(other, "STAFF", status);

    post(null, "/auth/password-reset", Map.of("email", emailOf(other))).expectStatus().isAccepted();

    staysAt(emailOf(other), 0);
  }

  @Test
  void aWeakPasswordIsRefusedAndTheCodeStaysUsable() {
    askForCode();
    var code = mailbox.waitForCode(emailOf(username));

    confirm(code, "short").expectStatus().isBadRequest();
    confirm(code, username + username)
        .expectStatus()
        .isBadRequest()
        .expectBody()
        .jsonPath("$.fields.newPassword")
        .exists();

    confirm(code, NEW_PASSWORD).expectStatus().isNoContent();
  }

  @Test
  void onlyAHashOfTheCodeIsSaved() {
    askForCode();
    var code = mailbox.waitForCode(emailOf(username));

    var saved =
        jdbc.sql("SELECT code_hash FROM password_reset_codes WHERE user_id = :id")
            .param("id", id)
            .query(String.class)
            .single();
    assertThat(saved).startsWith("{bcrypt}").doesNotContain(code);
  }

  private void askForCode() {
    // The address works in any case.
    post(null, "/auth/password-reset", Map.of("email", emailOf(username).toUpperCase()))
        .expectStatus()
        .isAccepted();
  }

  private ResponseSpec confirm(String code, String newPassword) {
    return confirm(emailOf(username), code, newPassword);
  }

  private ResponseSpec confirm(String email, String code, String newPassword) {
    return post(
        null,
        "/auth/password-reset/confirm",
        Map.of("email", email, "resetCode", code, "newPassword", newPassword));
  }

  private static void refused(ResponseSpec response) {
    response
        .expectStatus()
        .isBadRequest()
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("RESET_CODE_INVALID");
  }

  private static String wrong(String code) {
    return code.equals("00000000") ? "00000001" : "00000000";
  }

  /** Emails arrive late, so "no email" means that none came for a while. */
  private void staysAt(String address, int count) {
    await()
        .during(Duration.ofSeconds(1))
        .atMost(Duration.ofSeconds(5))
        .until(() -> mailbox.codes(address).size() == count);
  }
}
