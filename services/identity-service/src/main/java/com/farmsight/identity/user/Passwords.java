package com.farmsight.identity.user;

import com.farmsight.identity.error.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** The rules for passwords, and the only place that hashes or compares them. */
@Component
public class Passwords {

  static final int SHORTEST = 10;

  /** Bcrypt reads no more than this, so a longer password would be only partly checked. */
  static final int MOST_BYTES = 72;

  private final PasswordEncoder encoder;
  private final String hashOfNothing;

  Passwords(PasswordEncoder encoder) {
    this.encoder = encoder;
    this.hashOfNothing = encoder.encode("no account has this hash");
  }

  /** Returns the hash, or refuses the password and names the form field it came from. */
  public String hashNew(String password, String username, String field) {
    problemWith(password, username)
        .ifPresent(problem -> {
          throw ApiException.invalidField(field, problem);
        });
    return hash(password);
  }

  /** For a password from the settings, which was checked when the service started. */
  public String hash(String password) {
    return encoder.encode(password);
  }

  public static Optional<String> problemWith(String password, String username) {
    if (password.length() < SHORTEST) {
      return Optional.of("Use at least " + SHORTEST + " characters.");
    }
    if (password.getBytes(StandardCharsets.UTF_8).length > MOST_BYTES) {
      return Optional.of("This password is too long.");
    }
    if (password.toLowerCase(Locale.ROOT).contains(Users.normalize(username))) {
      return Optional.of("The password must not contain the username.");
    }
    return Optional.empty();
  }

  public boolean matches(String password, String hash) {
    return encoder.matches(password, hash);
  }

  /**
   * Takes as long as a real comparison. Without it, a fast answer would reveal that an account does
   * not exist.
   */
  public void pretendToCompare(String password) {
    encoder.matches(password, hashOfNothing);
  }
}
