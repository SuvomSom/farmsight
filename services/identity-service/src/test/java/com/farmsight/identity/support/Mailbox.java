package com.farmsight.identity.support;

import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Reads what the test mail server received. */
public class Mailbox {

  private static final Pattern CODE = Pattern.compile("\\b\\d{8}\\b");

  private final RestClient mailpit;

  Mailbox(String address) {
    this.mailpit = RestClient.create(address);
  }

  /** Emails are sent in the background, so this waits for the given number of them. */
  public List<String> waitForCodes(String receiver, int count) {
    await().atMost(Duration.ofSeconds(10)).until(() -> codes(receiver).size() == count);
    return codes(receiver);
  }

  public String waitForCode(String receiver) {
    return waitForCodes(receiver, 1).getFirst();
  }

  /** The codes sent to this address, newest first. */
  public List<String> codes(String receiver) {
    return get("/api/v1/search?query={query}", "to:" + receiver)
        .get("messages")
        .valueStream()
        .map(message -> get("/api/v1/message/{id}", message.get("ID").asString()))
        .map(message -> findCode(message.get("Text").asString()))
        .toList();
  }

  private JsonNode get(String address, String value) {
    return mailpit.get().uri(address, value).retrieve().body(JsonNode.class);
  }

  private static String findCode(String text) {
    var matcher = CODE.matcher(text);
    if (!matcher.find()) {
      throw new AssertionError("No code in the email: " + text);
    }
    return matcher.group();
  }
}
