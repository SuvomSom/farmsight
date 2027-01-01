package com.farmsight.common.logging;

import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;

/**
 * One ID that follows a request through every service, over REST and Kafka. It is kept in the
 * logger's context (MDC), so every log line written for the request carries it.
 */
public final class RequestId {

  /** The name of both the HTTP header and the Kafka header. */
  public static final String HEADER = "X-Request-ID";

  public static final String MDC_KEY = "requestId";

  /** The header comes from outside, so anything that could forge or flood a log is refused. */
  private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9-]{1,64}");

  private RequestId() {}

  public static String acceptOrNew(String candidate) {
    return candidate != null && SAFE.matcher(candidate).matches()
        ? candidate
        : UUID.randomUUID().toString();
  }

  /** Work that no request started, such as a timer, gets a new ID. */
  public static String currentOrNew() {
    return acceptOrNew(MDC.get(MDC_KEY));
  }
}
