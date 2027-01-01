package com.farmsight.identity.auth;

import com.farmsight.identity.user.User;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Makes the signed tokens that prove who a user is. */
@Component
public class Tokens {

  public static final String ISSUER = "farmsight-identity";
  static final String ROLE = "role";
  static final String FARM_ID = "farm_id";
  static final String SIGNED_IN_AT = "auth_time";
  static final String PASSWORD_VERSION = "password_version";

  private final JwtEncoder encoder;
  private final TokenSettings settings;
  private final Clock clock;

  Tokens(JwtEncoder encoder, TokenSettings settings, Clock clock) {
    this.encoder = encoder;
    this.settings = settings;
    this.clock = clock;
  }

  /** For someone who has just typed the right password. */
  SignInAnswer start(User user) {
    return create(user, clock.instant().truncatedTo(ChronoUnit.SECONDS));
  }

  /** The time of sign-in stays the same, so renewing can't keep a session open forever. */
  SignInAnswer renew(SignedInUser current) {
    return create(current.user(), current.signedInAt());
  }

  private SignInAnswer create(User user, Instant signedInAt) {
    var now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
    var endOfSession = signedInAt.plus(settings.longestSession());
    var expiry = now.plus(settings.lifetime());
    if (expiry.isAfter(endOfSession)) {
      expiry = endOfSession;
    }
    var claims =
        JwtClaimsSet.builder()
            .issuer(ISSUER)
            .subject(user.id().toString())
            .issuedAt(now)
            .expiresAt(expiry)
            .claim(ROLE, user.role().name())
            .claim(FARM_ID, user.farmId().toString())
            .claim(SIGNED_IN_AT, signedInAt.getEpochSecond())
            .claim(PASSWORD_VERSION, user.passwordVersion())
            .build();
    var token = encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue();
    return new SignInAnswer(token, expiry);
  }
}
