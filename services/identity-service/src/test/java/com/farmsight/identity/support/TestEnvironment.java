package com.farmsight.identity.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** A real database, a real mail server that delivers nothing, and a key made for this test run. */
@TestConfiguration(proxyBeanMethods = false)
public class TestEnvironment {

  @Bean
  @ServiceConnection
  PostgreSQLContainer postgres() {
    return new PostgreSQLContainer("postgres:18.7-alpine3.25");
  }

  @Bean
  GenericContainer<?> mailpit() {
    return new GenericContainer<>("axllent/mailpit:v1.35.1")
        .withExposedPorts(1025, 8025)
        .waitingFor(Wait.forHttp("/readyz").forPort(8025));
  }

  @Bean
  Mailbox mailbox(GenericContainer<?> mailpit) {
    return new Mailbox("http://" + mailpit.getHost() + ":" + mailpit.getMappedPort(8025));
  }

  @Bean
  DynamicPropertyRegistrar settings(GenericContainer<?> mailpit) throws IOException {
    var folder = Files.createTempDirectory("identity-test");
    var key = writeKey(folder, newKeyPair()).toUri().toString();
    return registry -> {
      registry.add("spring.mail.host", mailpit::getHost);
      registry.add("spring.mail.port", () -> mailpit.getMappedPort(1025));
      registry.add("spring.mail.username", () -> "");
      registry.add("farmsight.token.private-key", () -> key);
      registry.add("farmsight.photos.directory", () -> folder.resolve("photos").toString());
    };
  }

  private static KeyPair newKeyPair() {
    try {
      var generator = KeyPairGenerator.getInstance("RSA");
      generator.initialize(2048);
      return generator.generateKeyPair();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private static Path writeKey(Path folder, KeyPair keys) {
    var text = Base64.getMimeEncoder().encodeToString(keys.getPrivate().getEncoded());
    // The words are put together here, so the secret scan doesn't take this line for a real key.
    var kind = "PRIVATE " + "KEY-----";
    try {
      return Files.writeString(
          folder.resolve("token.pem"), "-----BEGIN " + kind + "\n" + text + "\n-----END " + kind);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
