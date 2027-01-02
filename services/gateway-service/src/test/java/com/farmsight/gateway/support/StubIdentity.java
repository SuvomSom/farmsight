package com.farmsight.gateway.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Stands in for identity-service, so these tests need neither Docker nor a database. It records
 * what the gateway sends and gives the answers a test asks for.
 */
public class StubIdentity {

  /** What arrived, apart from the gateway's own questions about a user. */
  public record Received(
      String method, String path, Map<String, List<String>> headers, byte[] body) {

    public List<String> header(String name) {
      return headers.entrySet().stream()
          .filter(header -> header.getKey().equalsIgnoreCase(name))
          .flatMap(header -> header.getValue().stream())
          .toList();
    }
  }

  private final HttpServer server;
  private final List<Received> received = new CopyOnWriteArrayList<>();
  private final AtomicInteger questions = new AtomicInteger();
  private volatile String role;
  private volatile int userStatus;
  private volatile int answerStatus;
  private volatile boolean broken;

  public StubIdentity() {
    try {
      server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
    server.createContext("/", this::answer);
    server.createContext("/users/me", this::answerAboutUser);
    server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    server.start();
    reset();
  }

  void reset() {
    received.clear();
    questions.set(0);
    role = "OWNER";
    userStatus = 200;
    answerStatus = 200;
    broken = false;
  }

  String url() {
    return "http://localhost:" + server.getAddress().getPort();
  }

  /** From now on the user has this role in the database. */
  public void userHasRole(String newRole) {
    role = newRole;
  }

  /** 401 is what identity answers about a blocked user or an old password. */
  public void answerAboutUserWith(int status) {
    userStatus = status;
  }

  public void answerWith(int status) {
    answerStatus = status;
  }

  /** Every connection closes without an answer, like a service that has just crashed. */
  public void crash() {
    broken = true;
  }

  public int questions() {
    return questions.get();
  }

  public List<Received> received() {
    return received;
  }

  private void answerAboutUser(HttpExchange exchange) throws IOException {
    questions.incrementAndGet();
    send(exchange, userStatus, "{\"username\":\"rahim\",\"role\":\"" + role + "\"}");
  }

  private void answer(HttpExchange exchange) throws IOException {
    received.add(
        new Received(
            exchange.getRequestMethod(),
            exchange.getRequestURI().toString(),
            Map.copyOf(exchange.getRequestHeaders()),
            exchange.getRequestBody().readAllBytes()));
    send(exchange, answerStatus, "{\"code\":\"FROM_IDENTITY\"}");
  }

  private void send(HttpExchange exchange, int status, String json) throws IOException {
    try (exchange) {
      if (broken) {
        return;
      }
      var requestId = exchange.getRequestHeaders().getFirst("X-Request-ID");
      if (requestId != null) {
        exchange.getResponseHeaders().set("X-Request-ID", requestId);
      }
      exchange.getResponseHeaders().set("Content-Type", "application/json");
      var body = json.getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(status, body.length);
      exchange.getResponseBody().write(body);
    }
  }
}
