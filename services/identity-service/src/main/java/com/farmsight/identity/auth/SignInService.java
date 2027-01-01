package com.farmsight.identity.auth;

import com.farmsight.identity.error.ApiException;
import com.farmsight.identity.user.Passwords;
import com.farmsight.identity.user.User;
import com.farmsight.identity.user.Users;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
class SignInService {

  private static final Logger audit = LoggerFactory.getLogger("audit");

  private final Users users;
  private final Passwords passwords;
  private final Tokens tokens;

  SignInService(Users users, Passwords passwords, Tokens tokens) {
    this.users = users;
    this.passwords = passwords;
    this.tokens = tokens;
  }

  SignInAnswer signIn(SignInForm form) {
    var user = findWithPassword(form);
    if (!user.isActive()) {
      audit.info("User {} was refused at sign-in: {}", user.id(), user.status());
      throw new ApiException(
          HttpStatus.FORBIDDEN,
          "ACCOUNT_" + user.status(),
          switch (user.status()) {
            case PENDING -> "This account is waiting for approval.";
            case REJECTED -> "This account was not approved.";
            default -> "This account is blocked.";
          });
    }
    audit.info("User {} signed in", user.id());
    return tokens.start(user);
  }

  /** The same answer for an unknown user and a wrong password, and in about the same time. */
  private User findWithPassword(SignInForm form) {
    var user = users.findByUsername(form.username());
    if (user.isEmpty()) {
      passwords.pretendToCompare(form.password());
      // The name is not logged, because people sometimes type their password in this field.
      audit.warn("Sign-in failed for an unknown username");
    } else if (!passwords.matches(form.password(), user.get().passwordHash())) {
      audit.warn("Sign-in failed for user {}: wrong password", user.get().id());
    } else {
      return user.get();
    }
    throw new ApiException(
        HttpStatus.UNAUTHORIZED, "SIGN_IN_FAILED", "The username or password is wrong.");
  }
}
