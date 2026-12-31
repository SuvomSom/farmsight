package com.farmsight.common.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import ch.qos.logback.classic.AsyncAppender;
import ch.qos.logback.classic.LoggerContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Checks the real console output of a running application, not the classes one by one. */
@ExtendWith(OutputCaptureExtension.class)
class JsonLoggingTest {

  private record BankAccount(String bank, String accountNumber) {}

  private static final class EmptyApplication {}

  private static final Logger log = LoggerFactory.getLogger(JsonLoggingTest.class);
  private static ConfigurableApplicationContext application;

  @BeforeAll
  static void start() {
    application =
        new SpringApplicationBuilder(EmptyApplication.class)
            .web(WebApplicationType.NONE)
            .run("--spring.application.name=capital-service");
  }

  @AfterAll
  static void stop() {
    application.close();
  }

  @Test
  void writesOneJsonObjectWithTheServiceNameAndRequestId(CapturedOutput output) {
    try (var ignored = MDC.putCloseable(RequestId.MDC_KEY, "phone-42")) {
      log.info("Withdrawal approved");
    }

    var line = lineContaining("Withdrawal approved", output);
    assertThat(line.at("/log/level").asString()).isEqualTo("INFO");
    assertThat(line.at("/service/name").asString()).isEqualTo("capital-service");
    assertThat(line.at("/requestId").asString()).isEqualTo("phone-42");
  }

  @Test
  void masksMessagesFieldsObjectsAndStackTraces(CapturedOutput output) {
    var account = new BankAccount("Sample Bank", "111222333");
    log.atError()
        .addKeyValue("account", account)
        .addKeyValue("accountNumber", 444555666L)
        .setCause(new IllegalStateException("token=777888999"))
        .log("Masking check for {}", account);

    var line = lineContaining("Masking check", output);
    assertThat(line.at("/message").asString()).contains("Sample Bank", "accountNumber=***");
    assertThat(line.at("/account").asString()).contains("Sample Bank", "accountNumber=***");
    assertThat(line.at("/accountNumber").asString()).isEqualTo("***");
    assertThat(line.at("/error/stack_trace").asString()).contains("token=***");
    assertThat(line.toString()).doesNotContain("111222333", "444555666", "777888999");
  }

  @Test
  void writesThroughAQueueThatNeverDropsALine() {
    var context = (LoggerContext) LoggerFactory.getILoggerFactory();
    var appender = context.getLogger(Logger.ROOT_LOGGER_NAME).getAppender("ASYNC");

    assertThat(appender)
        .isInstanceOfSatisfying(
            AsyncAppender.class,
            async -> {
              assertThat(async.getDiscardingThreshold()).isZero();
              assertThat(async.isNeverBlock()).isFalse();
            });
  }

  /** A separate thread writes the line, so it can appear a moment later. */
  private static JsonNode lineContaining(String text, CapturedOutput output) {
    await().until(() -> output.getOut().lines().anyMatch(line -> line.contains(text)));
    var line = output.getOut().lines().filter(l -> l.contains(text)).findFirst().orElseThrow();
    return JsonMapper.shared().readTree(line);
  }
}
