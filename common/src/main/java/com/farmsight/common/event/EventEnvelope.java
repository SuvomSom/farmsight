package com.farmsight.common.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/**
 * The outer part that is the same for every Kafka event. What happened is in {@code data}.
 *
 * @param eventId unique for each event, so a repeated delivery can be recognized
 * @param eventType what happened, for example {@code ExpenseEntered}
 * @param farmId the farm it belongs to
 * @param occurredAt when it happened, in UTC
 * @param data the details, described by the topic's schema in {@code contracts/}
 */
public record EventEnvelope(
    UUID eventId, String eventType, UUID farmId, Instant occurredAt, JsonNode data) {

  public EventEnvelope {
    Objects.requireNonNull(eventId, "eventId");
    Objects.requireNonNull(eventType, "eventType");
    Objects.requireNonNull(farmId, "farmId");
    Objects.requireNonNull(occurredAt, "occurredAt");
    Objects.requireNonNull(data, "data");
  }
}
