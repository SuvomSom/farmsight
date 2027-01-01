package com.farmsight.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;

class RequestIdTest {

  @AfterEach
  void clear() {
    MDC.clear();
  }

  @Test
  void keepsASafeId() {
    assertThat(RequestId.acceptOrNew("phone-42")).isEqualTo("phone-42");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "line\nbreak",
        "<script>",
        "a b",
        "12345678901234567890123456789012345678901234567890123456789012345"
      })
  void replacesAMissingOrUnsafeId(String candidate) {
    assertThat(RequestId.acceptOrNew(candidate)).isNotEqualTo(candidate).hasSize(36);
  }

  @Test
  void usesTheIdOfTheCurrentRequest() {
    MDC.put(RequestId.MDC_KEY, "phone-42");
    assertThat(RequestId.currentOrNew()).isEqualTo("phone-42");
  }
}
