package com.farmsight.identity.demo;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DemoSettingsTest {

  @ParameterizedTest
  @ValueSource(strings = {"", "short", "the investor1 password"})
  void demoModeDoesNotStartWithoutAGoodPassword(String password) {
    assertThatThrownBy(() -> new DemoSettings(true, password))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("SAMPLE_USER_PASSWORD");
  }

  @Test
  void withoutDemoModeNoPasswordIsNeeded() {
    assertThatCode(() -> new DemoSettings(false, "")).doesNotThrowAnyException();
  }
}
