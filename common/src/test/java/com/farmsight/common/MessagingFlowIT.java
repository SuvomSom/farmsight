package com.farmsight.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.farmsight.common.event.EventJson;
import com.farmsight.common.idempotency.ProcessedEvents;
import com.farmsight.common.logging.RequestId;
import com.farmsight.common.outbox.Outbox;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.kafka.KafkaContainer;

/** The whole path with a real database and a real Kafka: outbox, topic, consumer, repeat. */
@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
      "spring.flyway.locations=classpath:db/messaging",
      "spring.kafka.consumer.auto-offset-reset=earliest",
      "farmsight.outbox.poll-interval=100ms"
    })
@Import({TestDatabase.class, MessagingFlowIT.Messaging.class})
class MessagingFlowIT {

  private static final String TOPIC = "test.purchases.v1";

  record Purchase(String item, BigDecimal amount) {}

  @Autowired private Outbox outbox;
  @Autowired private TransactionTemplate transaction;
  @Autowired private KafkaTemplate<String, String> kafka;
  @Autowired private PurchaseListener listener;

  @Test
  void anEventReachesTheConsumerOnceWithItsRequestId() {
    var farmId = UUID.randomUUID();
    var purchase = new Purchase("Cattle feed", new BigDecimal("12345678901234567.89"));
    try (var ignored = MDC.putCloseable(RequestId.MDC_KEY, "phone-42")) {
      transaction.executeWithoutResult(
          status -> outbox.add(TOPIC, "PurchaseEntered", farmId, purchase));
    }

    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(() -> assertThat(listener.deliveries).hasSize(1));
    var delivered = listener.deliveries.getFirst();
    assertThat(delivered.key()).isEqualTo(farmId.toString());
    assertThat(listener.requestIds).containsExactly("phone-42");

    // Deliver exactly the same event again, as Kafka may do after a crash.
    kafka.send(TOPIC, delivered.key(), delivered.value());
    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(() -> assertThat(listener.deliveries).hasSize(2));
    assertThat(listener.results).containsExactly(true, false);
    assertThat(listener.posted).containsExactly(purchase);
  }

  @Test
  void givesUpSoonWhenKafkaIsDown() {
    assertThat(kafka.getProducerFactory().getConfigurationProperties())
        .containsEntry(ProducerConfig.MAX_BLOCK_MS_CONFIG, 5_000)
        .containsEntry(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 10_000);
  }

  static class PurchaseListener {

    private final EventJson json;
    private final ProcessedEvents processedEvents;
    final List<String> requestIds = new CopyOnWriteArrayList<>();
    final List<Purchase> posted = new CopyOnWriteArrayList<>();
    final List<Boolean> results = new CopyOnWriteArrayList<>();
    final List<ConsumerRecord<String, String>> deliveries = new CopyOnWriteArrayList<>();

    PurchaseListener(EventJson json, ProcessedEvents processedEvents) {
      this.json = json;
      this.processedEvents = processedEvents;
    }

    @KafkaListener(topics = TOPIC, groupId = "test-capital")
    void receive(ConsumerRecord<String, String> message) {
      var event = json.read(message.value());
      requestIds.add(MDC.get(RequestId.MDC_KEY));
      results.add(
          processedEvents.runOnce(
              event.eventId(), () -> posted.add(json.dataAs(event, Purchase.class))));
      // Last, because the test waits for it.
      deliveries.add(message);
    }
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class Messaging {

    @Bean
    @ServiceConnection
    KafkaContainer kafka() {
      return new KafkaContainer("apache/kafka:4.4.0");
    }

    @Bean
    NewTopic topic() {
      return new NewTopic(TOPIC, 1, (short) 1);
    }

    @Bean
    PurchaseListener purchaseListener(EventJson json, ProcessedEvents processedEvents) {
      return new PurchaseListener(json, processedEvents);
    }
  }
}
