package com.farmsight.identity.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordsTest {

  @ParameterizedTest
  @ValueSource(strings = {"1234567890", "correct horse battery", "পাসওয়ার্ড-নতুন"})
  void acceptsTenCharactersOrMoreInAnyLanguage(String password) {
    assertThat(Passwords.problemWith(password, "rahim")).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "123456789", "my-RAHIM-password"})
  void refusesAShortPasswordAndOneWithTheUsername(String password) {
    assertThat(Passwords.problemWith(password, "Rahim")).isPresent();
  }

  @Test
  void countsBytesForTheUpperLimit() {
    assertThat(Passwords.problemWith("a".repeat(72), "rahim")).isEmpty();
    assertThat(Passwords.problemWith("a".repeat(73), "rahim")).isPresent();
    assertThat(Passwords.problemWith("ক".repeat(25), "rahim")).isPresent();
  }
}
