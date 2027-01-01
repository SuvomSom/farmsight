package com.farmsight.identity.auth;

import com.farmsight.identity.user.User;
import com.farmsight.identity.user.Users;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/**
 * Turns a token with a good signature into a signed-in user. It looks the user up every time, so
 * blocking, a new role and a new password work here at once.
 */
@Component
public class TokenReader implements Converter<Jwt, AbstractAuthenticationToken> {

  private final Users users;

  TokenReader(Users users) {
    this.users = users;
  }

  @Override
  public AbstractAuthenticationToken convert(Jwt token) {
    var user =
        users
            .find(UUID.fromString(token.getSubject()))
            .filter(User::isActive)
            .filter(found -> hasCurrentPassword(token, found))
            .orElseThrow(() -> new InvalidBearerTokenException("The session has ended"));
    Long signedInAt = token.getClaim(Tokens.SIGNED_IN_AT);
    return UsernamePasswordAuthenticationToken.authenticated(
        new SignedInUser(user, Instant.ofEpochSecond(signedInAt)),
        null,
        List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
  }

  private static boolean hasCurrentPassword(Jwt token, User user) {
    Long version = token.getClaim(Tokens.PASSWORD_VERSION);
    return version == user.passwordVersion();
  }
}
