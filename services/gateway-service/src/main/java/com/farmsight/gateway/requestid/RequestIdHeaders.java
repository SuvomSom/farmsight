package com.farmsight.gateway.requestid;

import com.farmsight.common.logging.RequestId;
import org.springframework.cloud.gateway.server.mvc.filter.HttpHeadersFilter.RequestHttpHeadersFilter;
import org.springframework.cloud.gateway.server.mvc.filter.HttpHeadersFilter.ResponseHttpHeadersFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

/** The gateway gives each request its ID. Here the ID is passed on to the service behind it. */
@Configuration(proxyBeanMethods = false)
class RequestIdHeaders {

  @Bean
  RequestHttpHeadersFilter passOnRequestId() {
    return (headers, request) -> {
      var changed = copyOf(headers);
      changed.set(RequestId.HEADER, RequestId.currentOrNew());
      return changed;
    };
  }

  /** The gateway's own answer already has the ID. Without this it would be there twice. */
  @Bean
  ResponseHttpHeadersFilter removeRepeatedRequestId() {
    return (headers, response) -> {
      var changed = copyOf(headers);
      changed.remove(RequestId.HEADER);
      return changed;
    };
  }

  private static HttpHeaders copyOf(HttpHeaders headers) {
    var copy = new HttpHeaders();
    copy.putAll(headers);
    return copy;
  }
}
