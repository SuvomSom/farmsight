package com.farmsight.identity.config;

import com.farmsight.identity.auth.TokenReader;
import com.farmsight.identity.auth.TokenSettings;
import com.farmsight.identity.auth.Tokens;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {

  private static final String SUPER_ADMIN = "SUPER_ADMIN";

  @Bean
  SecurityFilterChain access(HttpSecurity http, TokenReader tokenReader) {
    return http.authorizeHttpRequests(rules ->
            rules
                .requestMatchers("/actuator/health/**", "/error")
                .permitAll()
                .requestMatchers(
                    HttpMethod.POST,
                    "/auth/sign-up",
                    "/auth/sign-in",
                    "/auth/password-reset",
                    "/auth/password-reset/confirm")
                .permitAll()
                .requestMatchers("/auth/renew", "/users/me/**")
                .authenticated()
                .requestMatchers("/users/**", "/demo/**")
                .hasRole(SUPER_ADMIN)
                // An address that someone forgets to list here stays closed.
                .anyRequest()
                .denyAll())
        .oauth2ResourceServer(
            server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(tokenReader)))
        // The token comes in a header, which another website can't make a browser send.
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .build();
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }

  @Bean
  SigningKey signingKey(TokenSettings settings) throws IOException, GeneralSecurityException {
    try (var file = settings.privateKey().getInputStream()) {
      var privateKey = (RSAPrivateCrtKey) RsaKeyConverters.pkcs8().convert(file);
      // The public key is part of the private one, so there is only one file to configure.
      var numbers = new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent());
      var publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(numbers);
      return new SigningKey(publicKey, privateKey);
    }
  }

  @Bean
  JwtEncoder jwtEncoder(SigningKey key) {
    return NimbusJwtEncoder.withKeyPair(key.publicKey(), key.privateKey()).build();
  }

  @Bean
  JwtDecoder jwtDecoder(SigningKey key) {
    var decoder = NimbusJwtDecoder.withPublicKey(key.publicKey()).build();
    decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(Tokens.ISSUER));
    return decoder;
  }

  record SigningKey(RSAPublicKey publicKey, RSAPrivateCrtKey privateKey) {

    /** The standard form would print the private key. */
    @Override
    public String toString() {
      return "SigningKey";
    }
  }
}
