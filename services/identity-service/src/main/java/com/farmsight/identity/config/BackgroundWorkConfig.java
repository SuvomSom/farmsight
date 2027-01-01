package com.farmsight.identity.config;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;

@Configuration(proxyBeanMethods = false)
@EnableAsync
class BackgroundWorkConfig {

  /** Work in another thread keeps the request ID, so its log lines can be found too. */
  @Bean
  TaskDecorator keepRequestId() {
    return work -> {
      var context = MDC.getCopyOfContextMap();
      return () -> {
        if (context != null) {
          MDC.setContextMap(context);
        }
        try {
          work.run();
        } finally {
          MDC.clear();
        }
      };
    };
  }
}
