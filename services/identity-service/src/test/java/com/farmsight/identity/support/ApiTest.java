package com.farmsight.identity.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Runs the whole service and calls it over HTTP, as the gateway will. The tests know nothing about
 * the classes inside.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestEnvironment.class)
public abstract class ApiTest {

  protected static final String PASSWORD = "correct horse battery";

  private static final String PASSWORD_HASH =
      PasswordEncoderFactories.createDelegatingPasswordEncoder().encode(PASSWORD);

  @Autowired protected JdbcClient jdbc;
  @Autowired protected Mailbox mailbox;
  @LocalServerPort private int port;

  private RestTestClient client;

  @BeforeEach
  void startEmpty() {
    jdbc.sql("DELETE FROM users").update();
    client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
  }

  protected RestTestClient.ResponseSpec get(String token, String path) {
    return send(HttpMethod.GET, token, path, null);
  }

  protected RestTestClient.ResponseSpec post(String token, String path, Object body) {
    return send(HttpMethod.POST, token, path, body);
  }

  protected RestTestClient.ResponseSpec put(String token, String path, Object body) {
    return send(HttpMethod.PUT, token, path, body);
  }

  /** Leave out the token or the body by passing null. */
  private RestTestClient.ResponseSpec send(
      HttpMethod method, String token, String path, Object body) {
    var request = client.method(method).uri(path);
    if (token != null) {
      request.header("Authorization", "Bearer " + token);
    }
    return body == null ? request.exchange() : request.body(body).exchange();
  }

  /** Saves a user directly, with {@link #PASSWORD} and an address made from the username. */
  protected UUID createUser(String username, String role, String status) {
    var id = UUID.randomUUID();
    var approved = status.equals("ACTIVE") || status.equals("BLOCKED");
    jdbc.sql(
            """
            INSERT INTO users (id, farm_id, username, full_name, email, phone, password_hash,
                               requested_role, role, status)
            SELECT :id, farms.id, :username, 'Sample User', :email, '01700000000', :hash,
                   :requestedRole, :role, :status
            FROM farms ORDER BY created_at LIMIT 1
            """)
        .param("id", id)
        .param("username", username)
        .param("email", emailOf(username))
        .param("hash", PASSWORD_HASH)
        .param("requestedRole", role.equals("SUPER_ADMIN") ? null : role)
        .param("role", approved ? role : null)
        .param("status", status)
        .update();
    return id;
  }

  protected static String emailOf(String username) {
    return username + "@example.com";
  }

  /** Creates an active user with this role and signs in. */
  protected String tokenFor(String username, String role) {
    createUser(username, role, "ACTIVE");
    return signIn(username);
  }

  protected String signIn(String username) {
    var answer =
        trySignIn(username, PASSWORD)
            .expectStatus()
            .isOk()
            .expectBody(Map.class)
            .returnResult()
            .getResponseBody();
    return (String) answer.get("token");
  }

  protected RestTestClient.ResponseSpec trySignIn(String username, String password) {
    return post(null, "/auth/sign-in", Map.of("username", username, "password", password));
  }

  protected String column(UUID userId, String name) {
    return jdbc.sql("SELECT " + name + "::text FROM users WHERE id = :id")
        .param("id", userId)
        .query(String.class)
        .optional()
        .orElse(null);
  }

  @SafeVarargs
  protected static <T> List<T> simultaneously(Callable<T>... actions) throws Exception {
    return simultaneously(List.of(actions));
  }

  /** Starts every action at the same moment, each in its own thread. */
  protected static <T> List<T> simultaneously(List<Callable<T>> actions) throws Exception {
    var start = new CyclicBarrier(actions.size());
    try (var threads = Executors.newFixedThreadPool(actions.size())) {
      var running = new ArrayList<Future<T>>();
      for (var action : actions) {
        running.add(
            threads.submit(() -> {
              start.await(10, TimeUnit.SECONDS);
              return action.call();
            }));
      }
      var results = new ArrayList<T>();
      for (var result : running) {
        results.add(result.get(30, TimeUnit.SECONDS));
      }
      return results;
    }
  }

  protected static int statusOf(RestTestClient.ResponseSpec response) {
    return response.returnResult().getStatus().value();
  }
}
