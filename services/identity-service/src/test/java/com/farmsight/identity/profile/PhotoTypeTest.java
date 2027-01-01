package com.farmsight.identity.profile;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PhotoTypeTest {

  @Test
  void refusesAFileThatIsEmptyOrHasOnlyTheFirstBytes() {
    assertThat(PhotoType.ofContent(new byte[0])).isEmpty();
    assertThat(PhotoType.ofContent(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF})).isEmpty();
  }

  @Test
  void theFileNameKeepsTheType() {
    for (var type : PhotoType.values()) {
      assertThat(PhotoType.ofFileName("x." + type.extension())).isEqualTo(type);
    }
  }
}
