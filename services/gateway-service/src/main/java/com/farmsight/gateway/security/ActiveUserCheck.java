package com.farmsight.gateway.security;

import com.farmsight.common.logging.RequestId;
import com.farmsight.gateway.error.ServiceUnavailableException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * A good signature proves who made the token, but not that the user may still come in. This asks
 * identity-service, and remembers the answer for a short time.
 *
 * <p>The role must still be the same too, because the other services trust the one in the token.
 */
@Component
public class ActiveUserCheck implements Converter<Jwt, AbstractAuthenticationToken> {

  private final RestClient identity;

  /**
   * The current role behind each token, or nothing when identity refused it. Kept by token and not
   * by user, so an old token's refusal can't stop someone who has just signed in again.
   */
  private final Cache<String, Optional<String>> currentRoles;

  ActiveUserCheck(
      RestClient.Builder http,
      @Value("${farmsight.identity-url}") String identityUrl,
      TokenSettings settings,
      Ticker ticker) {
    this.identity = http.baseUrl(identityUrl).build();
    this.currentRoles =
        Caffeine.newBuilder()
            .expireAfterWrite(settings.rememberAnswer())
            .maximumSize(10_000)
            .ticker(ticker)
            .build();
  }

  @Override
  public AbstractAuthenticationToken convert(Jwt token) {
    // Requests that arrive together wait here for one answer. A failure is not remembered.
    var currentRole = currentRoles.get(token.getTokenValue(), this::askIdentity);
    if (currentRole.isEmpty() || !currentRole.get().equals(token.getClaimAsString("role"))) {
      throw new InvalidBearerTokenException("The session has ended");
    }
    return new JwtAuthenticationToken(token, List.of());
  }

  private Optional<String> askIdentity(String token) {
    try {
      var user =
          identity
              .get()
              .uri("/users/me")
              .headers(headers -> {
                headers.setBearerAuth(token);
                headers.set(RequestId.HEADER, RequestId.currentOrNew());
              })
              .retrieve()
              .body(CurrentUser.class);
      return Optional.of(user.role());
    } catch (HttpClientErrorException.Unauthorized refused) {
      return Optional.empty();
    } catch (RestClientException noAnswer) {
      throw new ServiceUnavailableException(noAnswer);
    }
  }

  /** The only part of identity's answer that is needed here. */
  private record CurrentUser(String role) {}
}
