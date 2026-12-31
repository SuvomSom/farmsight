package com.farmsight.common.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.farmsight.common.TestApplication;
import com.farmsight.common.TestDatabase;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(
    classes = TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
      "spring.flyway.locations=classpath:db/messaging",
      "farmsight.outbox.poll-interval=1h"
    })
@Import(TestDatabase.class)
class ProcessedEventsIT {

  @Autowired private ProcessedEvents processedEvents;

  private final UUID eventId = UUID.randomUUID();
  private final AtomicInteger runs = new AtomicInteger();

  @Test
  void skipsARepeatedEvent() {
    assertThat(processedEvents.runOnce(eventId, runs::incrementAndGet)).isTrue();
    assertThat(processedEvents.runOnce(eventId, runs::incrementAndGet)).isFalse();

    assertThat(runs).hasValue(1);
  }

  @Test
  void letsAFailedEventBeTriedAgain() {
    assertThatThrownBy(() ->
            processedEvents.runOnce(
                eventId,
                () -> {
                  throw new IllegalStateException("database is busy");
                }))
        .hasMessage("database is busy");

    assertThat(processedEvents.runOnce(eventId, runs::incrementAndGet)).isTrue();
  }

  @Test
  void runsOnceWhenTheSameEventArrivesInManyThreadsTogether() throws Exception {
    var copies = 8;
    var start = new CountDownLatch(1);
    var results = new ArrayList<Future<Boolean>>();
    try (var threads = Executors.newFixedThreadPool(copies)) {
      for (int i = 0; i < copies; i++) {
        results.add(
            threads.submit(() -> {
              start.await();
              return processedEvents.runOnce(eventId, runs::incrementAndGet);
            }));
      }
      start.countDown();
      int accepted = 0;
      for (var result : results) {
        accepted += result.get(30, TimeUnit.SECONDS) ? 1 : 0;
      }
      assertThat(accepted).isEqualTo(1);
    }
    assertThat(runs).hasValue(1);
  }
}
