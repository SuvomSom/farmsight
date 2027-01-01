package com.farmsight.common.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

class EventJsonTest {

  private record Purchase(String item, BigDecimal amount) {}

  private final EventJson json = new EventJson(JsonMapper.builder().build());

  @ParameterizedTest
  @ValueSource(strings = {"0.10", "1250.50", "100000", "12345678901234567.89"})
  void keepsAmountsExact(String amount) {
    var purchase = new Purchase("Cattle feed", new BigDecimal(amount));
    var sent = event(purchase);

    var received = json.read(json.write(sent));

    assertThat(json.dataAs(received, Purchase.class).amount())
        .isEqualByComparingTo(purchase.amount());
    assertThat(received.eventId()).isEqualTo(sent.eventId());
    assertThat(received.farmId()).isEqualTo(sent.farmId());
    assertThat(received.eventType()).isEqualTo("ExpenseEntered");
  }

  @Test
  void writesTheTimeAsReadableUtc() {
    assertThat(json.write(event("anything"))).contains("\"occurredAt\":\"2027-01-02T03:04:05Z\"");
  }

  @ParameterizedTest
  @ValueSource(strings = {"not json", "{}", "{\"eventType\":\"ExpenseEntered\"}"})
  void refusesAnIncompleteEvent(String text) {
    assertThatThrownBy(() -> json.read(text)).isInstanceOf(JacksonException.class);
  }

  private EventEnvelope event(Object data) {
    return new EventEnvelope(
        UUID.randomUUID(),
        "ExpenseEntered",
        UUID.randomUUID(),
        Instant.parse("2027-01-02T03:04:05Z"),
        json.toData(data));
  }
}
