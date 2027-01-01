package com.farmsight.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.farmsight.common.outbox.OutboxPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.kafka.core.KafkaTemplate;

class MessagingAutoConfigurationTest {

  @Test
  void isInactiveInAServiceWithoutKafka() {
    new ApplicationContextRunner()
        .withClassLoader(new FilteredClassLoader(KafkaTemplate.class))
        .withConfiguration(AutoConfigurations.of(MessagingAutoConfiguration.class))
        .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(OutboxPublisher.class));
  }
}
