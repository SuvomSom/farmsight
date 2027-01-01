package com.farmsight.identity.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.farmsight.identity.user.Role;
import com.farmsight.identity.user.User;
import com.farmsight.identity.user.UserStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;

/** When a session ends. The clock is set by the test, so nobody waits for 12 hours. */
class TokensTest {

  private static final Instant MORNING = Instant.parse("2027-01-02T06:00:00Z");
  private static final TokenSettings SETTINGS =
      new TokenSettings(null, Duration.ofMinutes(15), Duration.ofHours(12));
  private static final User USER =
      new User(
          UUID.randomUUID(),
          UUID.randomUUID(),
          "rahim",
          "Rahim Sample",
          "rahim@example.com",
          "01700000000",
          "hash",
          1,
          Role.STAFF,
          Role.STAFF,
          UserStatus.ACTIVE,
          null,
          OffsetDateTime.now());

  private final JwtEncoder encoder = mock(JwtEncoder.class);

  @BeforeEach
  void signAnything() {
    var signed = mock(Jwt.class);
    when(signed.getTokenValue()).thenReturn("signed");
    when(encoder.encode(any())).thenReturn(signed);
  }

  @Test
  void aTokenWorksForFifteenMinutes() {
    assertThat(tokensAt(MORNING).start(USER).expiresAt()).isEqualTo("2027-01-02T06:15:00Z");
  }

  @Test
  void renewingAddsFifteenMinutes() {
    var noon = Instant.parse("2027-01-02T12:00:00Z");

    assertThat(tokensAt(noon).renew(new SignedInUser(USER, MORNING)).expiresAt())
        .isEqualTo("2027-01-02T12:15:00Z");
  }

  @Test
  void noTokenLastsLongerThanTwelveHoursAfterSignIn() {
    var almostTwelveHoursLater = Instant.parse("2027-01-02T17:55:00Z");

    assertThat(tokensAt(almostTwelveHoursLater).renew(new SignedInUser(USER, MORNING)).expiresAt())
        .isEqualTo("2027-01-02T18:00:00Z");
  }

  private Tokens tokensAt(Instant time) {
    return new Tokens(encoder, SETTINGS, Clock.fixed(time, ZoneOffset.UTC));
  }
}
