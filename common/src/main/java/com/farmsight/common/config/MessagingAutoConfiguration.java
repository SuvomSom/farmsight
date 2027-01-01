package com.farmsight.common.config;

import com.farmsight.common.event.EventJson;
import com.farmsight.common.idempotency.ProcessedEvents;
import com.farmsight.common.logging.RequestIdRecordInterceptor;
import com.farmsight.common.outbox.Outbox;
import com.farmsight.common.outbox.OutboxPublisher;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.DefaultKafkaProducerFactoryCustomizer;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.support.TransactionOperations;
import tools.jackson.databind.json.JsonMapper;

/**
 * Active in every service that uses both a database and Kafka. The service must also add {@code
 * classpath:db/messaging} to its Flyway locations, which creates the two tables used here.
 */
@AutoConfiguration(
    after = {
      JacksonAutoConfiguration.class,
      JdbcClientAutoConfiguration.class,
      KafkaAutoConfiguration.class,
      TransactionAutoConfiguration.class
    })
@ConditionalOnClass({JdbcClient.class, KafkaTemplate.class})
@EnableScheduling
public class MessagingAutoConfiguration {

  @Bean
  EventJson eventJson(JsonMapper mapper) {
    return new EventJson(mapper);
  }

  @Bean
  Outbox outbox(JdbcClient jdbc, EventJson json) {
    return new Outbox(jdbc, json);
  }

  @Bean
  OutboxPublisher outboxPublisher(
      JdbcClient jdbc, KafkaTemplate<String, String> kafka, TransactionOperations transaction) {
    return new OutboxPublisher(jdbc, kafka, transaction);
  }

  @Bean
  ProcessedEvents processedEvents(JdbcClient jdbc, TransactionOperations transaction) {
    return new ProcessedEvents(jdbc, transaction);
  }

  @Bean
  RequestIdRecordInterceptor requestIdRecordInterceptor() {
    return new RequestIdRecordInterceptor();
  }

  /**
   * Kafka's defaults wait up to two minutes for a broker that is down. The publisher holds a
   * database connection while it waits, so it gives up sooner and tries again later.
   */
  @Bean
  DefaultKafkaProducerFactoryCustomizer shortProducerTimeouts() {
    return factory ->
        factory.updateConfigs(
            Map.of(
                ProducerConfig.MAX_BLOCK_MS_CONFIG, 5_000,
                ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 5_000,
                ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 10_000));
  }
}
