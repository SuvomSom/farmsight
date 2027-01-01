package com.farmsight.common.idempotency;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionOperations;

/** Makes sure that an event delivered more than once changes the data only once. */
public class ProcessedEvents {

  private final JdbcClient jdbc;
  private final TransactionOperations transaction;

  public ProcessedEvents(JdbcClient jdbc, TransactionOperations transaction) {
    this.jdbc = jdbc;
    this.transaction = transaction;
  }

  /**
   * Runs the action if this event is new. The event ID and the action's changes are saved in one
   * transaction, so if the action fails the event still counts as new and can be tried again.
   *
   * @return false if the event was processed before and the action was skipped
   */
  public boolean runOnce(UUID eventId, Runnable action) {
    return transaction.execute(status -> {
      if (!remember(eventId)) {
        return false;
      }
      action.run();
      return true;
    });
  }

  /** If another transaction is saving the same ID now, PostgreSQL waits here for it to finish. */
  private boolean remember(UUID eventId) {
    return jdbc.sql(
                "INSERT INTO processed_events (event_id) VALUES (:eventId) ON CONFLICT DO NOTHING")
            .param("eventId", eventId)
            .update()
        == 1;
  }
}
