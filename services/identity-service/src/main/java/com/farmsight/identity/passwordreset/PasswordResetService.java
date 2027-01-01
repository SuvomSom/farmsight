package com.farmsight.identity.passwordreset;

import com.farmsight.identity.error.ApiException;
import com.farmsight.identity.user.Passwords;
import com.farmsight.identity.user.User;
import com.farmsight.identity.user.UserStatus;
import com.farmsight.identity.user.Users;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Lets someone who forgot the password set a new one with a code from an email.
 *
 * <p>A code has 8 digits, so 100 million are possible. With 5 guesses for each code and 3 codes an
 * hour, guessing one is not practical.
 */
@Service
class PasswordResetService {

  static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
  static final int MOST_ATTEMPTS = 5;
  static final int MOST_CODES_PER_HOUR = 3;

  private static final Logger audit = LoggerFactory.getLogger("audit");

  private final SecureRandom random = new SecureRandom();
  private final Users users;
  private final ResetCodes codes;
  private final Passwords passwords;
  private final PasswordEncoder encoder;
  private final TransactionOperations transaction;

  PasswordResetService(
      Users users,
      ResetCodes codes,
      Passwords passwords,
      PasswordEncoder encoder,
      TransactionOperations transaction) {
    this.users = users;
    this.codes = codes;
    this.passwords = passwords;
    this.encoder = encoder;
    this.transaction = transaction;
  }

  /** Saves a new code and returns it, or nothing if this person may not get one now. */
  Optional<String> createCode(String email) {
    return transaction.execute(status -> {
      var user = lock(email).filter(PasswordResetService::mayReset);
      if (user.isEmpty()) {
        return Optional.empty();
      }
      var id = user.get().id();
      if (codes.countInLastHour(id) >= MOST_CODES_PER_HOUR) {
        audit.warn("User {} asked for too many password reset codes", id);
        return Optional.empty();
      }
      var code = "%08d".formatted(random.nextInt(100_000_000));
      codes.add(id, encoder.encode(code), CODE_LIFETIME);
      audit.info("User {} asked for a password reset code", id);
      return Optional.of(code);
    });
  }

  void setNewPassword(String email, String code, String newPassword) {
    // The exception is thrown after the transaction, or the failed attempt would not be saved.
    boolean changed = transaction.execute(status -> tryToChange(email, code, newPassword));
    if (!changed) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "RESET_CODE_INVALID",
          "This code is wrong, used or too old. Ask for a new one.");
    }
  }

  private boolean tryToChange(String email, String code, String newPassword) {
    var user = lock(email).filter(PasswordResetService::mayReset);
    var usable = user.flatMap(found -> codes.findUsable(found.id(), MOST_ATTEMPTS));
    if (usable.isEmpty()) {
      passwords.pretendToCompare(code);
      return false;
    }
    var id = user.get().id();
    if (!encoder.matches(code, usable.get().codeHash())) {
      codes.countFailedAttempt(usable.get().id());
      audit.warn("User {} entered a wrong password reset code", id);
      return false;
    }
    var hash = passwords.hashNew(newPassword, user.get().username(), "newPassword");
    users.updatePassword(id, hash);
    codes.markUsed(usable.get().id());
    audit.info("User {} set a new password with a reset code", id);
    return true;
  }

  /** Requests for one person go one after the other, so every wrong guess is counted. */
  private Optional<User> lock(String email) {
    return users.findByEmail(email).flatMap(found -> users.findAndLock(found.id(), found.farmId()));
  }

  private static boolean mayReset(User user) {
    return user.status() == UserStatus.ACTIVE || user.status() == UserStatus.PENDING;
  }
}
