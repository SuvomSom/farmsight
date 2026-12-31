# Common

Technical code that every service needs, so the services don't copy it from each other. It holds no business rules.

| Package | What it does |
|---|---|
| `event` | The envelope around every Kafka event, and its JSON form |
| `outbox` | Saves outgoing events with the data they describe, then sends them |
| `idempotency` | Makes a repeated event change the data only once |
| `logging` | Request ID, JSON log lines and masking |
| `web` | Gives every HTTP request its ID |
| `config` | Turns the parts above on |

## Use it in a service

Add `common` to the service's `pom.xml`. Spring Boot then turns on what fits:

- **JSON logs:** always.
- **Request ID over HTTP:** in every web service.
- **Outbox and repeat check:** in every service that has Kafka. It also needs the two tables:

  ```yaml
  spring:
    flyway:
      locations: classpath:db/messaging, classpath:db/migration
  ```

  `db/messaging` uses version 0.x. The service's own migrations start at `V1`.

## Send an event

```java
@Transactional
public void enter(Expense expense) {
  expenses.save(expense);
  outbox.add("operations.transactions.v1", "ExpenseEntered", farmId, details);
}
```

Both lines are saved together or not at all. A timer sends the event to Kafka about half a second later. If Kafka is down, the event waits in `outbox_events`. Calling `add` without a transaction is an error.

## Receive an event

```java
@KafkaListener(topics = "operations.transactions.v1")
void receive(ConsumerRecord<String, String> message) {
  var event = eventJson.read(message.value());
  processedEvents.runOnce(event.eventId(), () -> ledger.post(...));
}
```

Kafka may deliver an event twice. `runOnce` skips the second one. If the action fails, nothing is saved and the event can be tried again.

## Logs

Every line is one JSON object. The program puts lines in a queue and a separate thread writes them, so a request doesn't wait for the console. No line is dropped when the queue is full, but lines still in the queue are lost if the process is killed.

Passwords, tokens, account numbers, phone numbers and most of each email address are replaced with `***`. This is a safety net and can't recognize every secret, so never log a password or bank details on purpose.

## Known limits

- One event that Kafka always refuses holds back every later event of that service, because sending them first would change the order. The log shows a warning on every attempt.
- Rows in `outbox_events` and `processed_events` are never deleted yet.
