package com.farmsight.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.farmsight.common.TestApplication;
import com.farmsight.common.TestDatabase;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

/** The outbox with a real database and a pretend Kafka that can be told to fail. */
@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
      "spring.flyway.locations=classpath:db/messaging",
      // The timer must not interfere. Each test publishes when it wants to.
      "farmsight.outbox.poll-interval=1h"
    })
@Import(TestDatabase.class)
class OutboxIT {

  private static final UUID FARM = UUID.randomUUID();

  @Autowired private Outbox outbox;
  @Autowired private JdbcClient jdbc;
  @Autowired private TransactionTemplate transaction;

  @SuppressWarnings("unchecked")
  private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);

  private final List<String> sent = Collections.synchronizedList(new ArrayList<>());
  private OutboxPublisher publisher;

  @BeforeEach
  void prepare() {
    jdbc.sql("DELETE FROM outbox_events").update();
    publisher = new OutboxPublisher(jdbc, kafka, transaction);
    kafkaWorks();
  }

  @Test
  void refusesAnEventOutsideATransaction() {
    assertThatThrownBy(() -> outbox.add("topic", "Type", FARM, Map.of()))
        .isInstanceOf(IllegalTransactionStateException.class);
  }

  @Test
  void savesNoEventWhenTheChangeIsRolledBack() {
    transaction.executeWithoutResult(status -> {
      outbox.add("topic", "Type", FARM, Map.of());
      status.setRollbackOnly();
    });

    assertThat(waiting()).isZero();
  }

  @Test
  void publishesEachEventOnceAndInOrder() {
    add("first", "second", "third");

    publisher.publishPending();
    publisher.publishPending();

    assertThat(sent).containsExactly("first", "second", "third");
    assertThat(waiting()).isZero();
  }

  @Test
  void keepsTheOrderWhenKafkaFailsHalfway() {
    add("first", "second", "third");
    kafkaFailsFor("second", CompletableFuture.failedFuture(new KafkaException("broker is down")));

    publisher.publishPending();
    assertThat(sent).containsExactly("first");
    assertThat(waiting()).isEqualTo(2);

    kafkaWorks();
    publisher.publishPending();
    assertThat(sent).containsExactly("first", "second", "third");
    assertThat(waiting()).isZero();
  }

  @Test
  void keepsTheEventWhenKafkaCannotBeReachedAtAll() {
    add("first");
    when(kafka.send(any(ProducerRecord.class))).thenThrow(new KafkaException("no connection"));

    publisher.publishPending();

    assertThat(waiting()).isEqualTo(1);
  }

  @Test
  void onlyOneCopyOfTheServicePublishesAtATime() throws Exception {
    add("first");
    var sending = new CountDownLatch(1);
    var confirmation = new CompletableFuture<Object>();
    when(kafka.send(any(ProducerRecord.class)))
        .thenAnswer(call -> {
          sent.add("first");
          sending.countDown();
          return confirmation;
        });

    var firstCopy = CompletableFuture.runAsync(publisher::publishPending);
    assertThat(sending.await(10, TimeUnit.SECONDS)).isTrue();
    try {
      var secondCopy = new OutboxPublisher(jdbc, kafka, transaction);
      // Without the lock it would send too and wait, so the time limit makes the test fail.
      CompletableFuture.runAsync(secondCopy::publishPending).get(10, TimeUnit.SECONDS);
    } finally {
      confirmation.complete(null);
    }
    firstCopy.get(10, TimeUnit.SECONDS);

    assertThat(sent).containsExactly("first");
    assertThat(waiting()).isZero();
  }

  private void add(String... topics) {
    transaction.executeWithoutResult(status -> {
      for (var topic : topics) {
        outbox.add(topic, "Type", FARM, Map.of());
      }
    });
  }

  private long waiting() {
    return jdbc.sql("SELECT count(*) FROM outbox_events WHERE published_at IS NULL")
        .query(Long.class)
        .single();
  }

  private void kafkaWorks() {
    kafkaFailsFor("nothing", null);
  }

  private void kafkaFailsFor(String topic, CompletableFuture<?> failure) {
    when(kafka.send(any(ProducerRecord.class)))
        .thenAnswer(call -> {
          var message = call.<ProducerRecord<String, String>>getArgument(0);
          if (message.topic().equals(topic)) {
            return failure;
          }
          sent.add(message.topic());
          return CompletableFuture.completedFuture(null);
        });
  }
}
