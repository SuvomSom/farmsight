package com.farmsight.common.outbox;

import com.farmsight.common.logging.RequestId;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutionException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Sends saved events to Kafka, oldest first.
 *
 * <p>An event is marked as published only after Kafka confirms it. A crash between the two sends it
 * again, so consumers must ignore repeats. If an event can't be sent, the later ones wait, because
 * sending them first would change the order.
 */
public class OutboxPublisher {

  private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
  private static final int BATCH_SIZE = 100;

  /** Any fixed number works, as long as nothing else in the database locks the same one. */
  private static final long LOCK_ID = 7_301_001L;

  private final JdbcClient jdbc;
  private final KafkaTemplate<String, String> kafka;
  private final TransactionOperations transaction;

  public OutboxPublisher(
      JdbcClient jdbc, KafkaTemplate<String, String> kafka, TransactionOperations transaction) {
    this.jdbc = jdbc;
    this.kafka = kafka;
    this.transaction = transaction;
  }

  @Scheduled(fixedDelayString = "${farmsight.outbox.poll-interval:500ms}")
  public void publishPending() {
    transaction.executeWithoutResult(status -> {
      if (!lockForThisTransaction()) {
        return;
      }
      for (PendingEvent event : nextBatch()) {
        if (!send(event)) {
          return;
        }
        markPublished(event);
      }
    });
  }

  /** During a release two copies of a service run. Only one may publish, or order is lost. */
  private boolean lockForThisTransaction() {
    return jdbc.sql("SELECT pg_try_advisory_xact_lock(:id)")
        .param("id", LOCK_ID)
        .query(Boolean.class)
        .single();
  }

  private List<PendingEvent> nextBatch() {
    return jdbc.sql(
            """
            SELECT position, event_id, topic, event_key, request_id, event
            FROM outbox_events
            WHERE published_at IS NULL
            ORDER BY position
            LIMIT :limit
            """)
        .param("limit", BATCH_SIZE)
        .query(PendingEvent.class)
        .list();
  }

  private boolean send(PendingEvent event) {
    var message = new ProducerRecord<>(event.topic(), event.eventKey(), event.event());
    message.headers().add(RequestId.HEADER, event.requestId().getBytes(StandardCharsets.UTF_8));
    try (var ignored = MDC.putCloseable(RequestId.MDC_KEY, event.requestId())) {
      try {
        kafka.send(message).get();
        log.info("Published event {} to {}", event.eventId(), event.topic());
        return true;
      } catch (ExecutionException | KafkaException e) {
        log.warn(
            "Could not publish event {} to {}. It stays in the outbox and will be tried again.",
            event.eventId(),
            event.topic(),
            e);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      return false;
    }
  }

  private void markPublished(PendingEvent event) {
    jdbc.sql("UPDATE outbox_events SET published_at = now() WHERE position = :position")
        .param("position", event.position())
        .update();
  }
}
