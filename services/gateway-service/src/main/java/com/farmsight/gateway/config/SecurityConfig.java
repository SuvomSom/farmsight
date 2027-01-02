package com.farmsight.gateway.config;

import com.farmsight.gateway.ratelimit.RateLimitFilter;
import com.farmsight.gateway.ratelimit.RateLimitSettings;
import com.farmsight.gateway.security.ActiveUserCheck;
import com.farmsight.gateway.security.TokenSettings;
import com.github.benmanes.caffeine.cache.Ticker;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

  /**
   * The addresses that work without a token. Strangers can reach them, so they are limited more.
   */
  private static final RequestMatcher FORMS =
      new OrRequestMatcher(
          form("/auth/sign-up"),
          form("/auth/sign-in"),
          form("/auth/password-reset"),
          form("/auth/password-reset/confirm"));

  private static RequestMatcher form(String path) {
    return PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, path);
  }

  @Bean
  SecurityFilterChain access(
      HttpSecurity http,
      ActiveUserCheck activeUserCheck,
      RateLimitSettings limits,
      Ticker ticker,
      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) {
    // Errors found before a request reaches its address get the same kind of answer as later ones.
    AuthenticationEntryPoint refuse =
        (request, response, refusal) -> errors.resolveException(request, response, null, refusal);

    return http.authorizeHttpRequests(rules ->
            rules
                .requestMatchers(FORMS)
                .permitAll()
                .requestMatchers("/actuator/health/**", "/error")
                .permitAll()
                .anyRequest()
                .authenticated())
        .oauth2ResourceServer(server ->
            server
                .jwt(jwt -> jwt.jwtAuthenticationConverter(activeUserCheck))
                .authenticationEntryPoint(refuse))
        // After the token check, because a signed-in user is counted by user and not by address.
        .addFilterBefore(
            new RateLimitFilter(FORMS, limits, ticker, errors), AuthorizationFilter.class)
        // The token comes in a header, which another website can't make a browser send.
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .build();
  }

  /** The public key can check a token but can't make one. */
  @Bean
  JwtDecoder jwtDecoder(TokenSettings settings) throws IOException {
    try (var file = settings.publicKey().getInputStream()) {
      var decoder = NimbusJwtDecoder.withPublicKey(RsaKeyConverters.x509().convert(file)).build();
      decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("farmsight-identity"));
      return decoder;
    }
  }

  /** The clock of everything that is forgotten after a while. Tests replace it. */
  @Bean
  Ticker ticker() {
    return Ticker.systemTicker();
  }
}
