package com.farmsight.common.logging;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.MDC;
import org.springframework.kafka.listener.RecordInterceptor;

/** Continues the request ID of the service that sent the event. */
public class RequestIdRecordInterceptor implements RecordInterceptor<Object, Object> {

  @Override
  public ConsumerRecord<Object, Object> intercept(
      ConsumerRecord<Object, Object> message, Consumer<Object, Object> consumer) {
    var header = message.headers().lastHeader(RequestId.HEADER);
    var candidate =
        header == null || header.value() == null
            ? null
            : new String(header.value(), StandardCharsets.UTF_8);
    MDC.put(RequestId.MDC_KEY, RequestId.acceptOrNew(candidate));
    return message;
  }

  /** Called after error handling, so the log lines about a failure still carry the ID. */
  @Override
  public void clearThreadState(Consumer<?, ?> consumer) {
    MDC.remove(RequestId.MDC_KEY);
  }
}
