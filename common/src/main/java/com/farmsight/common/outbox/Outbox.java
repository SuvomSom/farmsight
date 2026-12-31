package com.farmsight.common.outbox;

import com.farmsight.common.event.EventEnvelope;
import com.farmsight.common.event.EventJson;
import com.farmsight.common.logging.RequestId;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Saves outgoing events in the service's own database, in the same transaction as the change they
 * describe. Either both are saved or neither is. {@link OutboxPublisher} sends them afterwards.
 */
public class Outbox {

  private final JdbcClient jdbc;
  private final EventJson json;

  public Outbox(JdbcClient jdbc, EventJson json) {
    this.jdbc = jdbc;
    this.json = json;
  }

  /** Fails if the caller has no open transaction, because the event could then be lost. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void add(String topic, String eventType, UUID farmId, Object data) {
    var event =
        new EventEnvelope(UUID.randomUUID(), eventType, farmId, Instant.now(), json.toData(data));
    jdbc.sql(
            """
            INSERT INTO outbox_events (event_id, topic, event_key, request_id, event)
            VALUES (:eventId, :topic, :key, :requestId, :event)
            """)
        .param("eventId", event.eventId())
        .param("topic", topic)
        // Kafka keeps the order of events that have the same key, so each farm stays in order.
        .param("key", farmId.toString())
        .param("requestId", RequestId.currentOrNew())
        .param("event", json.write(event))
        .update();
  }
}
