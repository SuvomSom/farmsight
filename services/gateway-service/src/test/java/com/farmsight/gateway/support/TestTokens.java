package com.farmsight.gateway.support;

import java.io.IOException;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Makes tokens as identity-service does, with a key made for this test run. */
public class TestTokens {

  private static final String ISSUER = "farmsight-identity";

  private final KeyPair keys;

  public TestTokens() {
    try {
      var generator = KeyPairGenerator.getInstance("RSA");
      generator.initialize(2048);
      keys = generator.generateKeyPair();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Each call is another user. */
  public String owner() {
    return token(ISSUER, Duration.ofMinutes(15));
  }

  public String expired() {
    return token(ISSUER, Duration.ofMinutes(-5));
  }

  public String fromAnotherIssuer() {
    return token("someone-else", Duration.ofMinutes(15));
  }

  private String token(String issuer, Duration validFor) {
    var expiry = Instant.now().plus(validFor);
    var claims =
        JwtClaimsSet.builder()
            .issuer(issuer)
            .subject(UUID.randomUUID().toString())
            .issuedAt(expiry.minus(Duration.ofMinutes(15)))
            .expiresAt(expiry)
            .claim("role", "OWNER")
            .build();
    return NimbusJwtEncoder.withKeyPair(
            (RSAPublicKey) keys.getPublic(), (RSAPrivateKey) keys.getPrivate())
        .build()
        .encode(JwtEncoderParameters.from(claims))
        .getTokenValue();
  }

  String publicKeyFile() {
    var text = Base64.getMimeEncoder().encodeToString(keys.getPublic().getEncoded());
    try {
      var file = Files.createTempFile("gateway-test", ".pem");
      file.toFile().deleteOnExit();
      Files.writeString(
          file, "-----BEGIN PUBLIC KEY-----\n" + text + "\n-----END PUBLIC KEY-----\n");
      return file.toUri().toString();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
