package com.farmsight.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.farmsight.common.config.WebAutoConfiguration;
import com.farmsight.common.logging.RequestId;
import jakarta.servlet.ServletException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

  private final RequestIdFilter filter = new RequestIdFilter();
  private final MockHttpServletRequest request = new MockHttpServletRequest();
  private final MockHttpServletResponse response = new MockHttpServletResponse();

  @Test
  void continuesTheIdItReceivesAndRemovesItAfterwards() throws Exception {
    request.addHeader(RequestId.HEADER, "phone-42");
    var seen = new AtomicReference<String>();

    filter.doFilter(request, response, (req, res) -> seen.set(MDC.get(RequestId.MDC_KEY)));

    assertThat(seen).hasValue("phone-42");
    assertThat(response.getHeader(RequestId.HEADER)).isEqualTo("phone-42");
    assertThat(MDC.get(RequestId.MDC_KEY)).isNull();
  }

  @Test
  void createsAnIdWhenThereIsNone() throws Exception {
    var seen = new AtomicReference<String>();

    filter.doFilter(request, response, (req, res) -> seen.set(MDC.get(RequestId.MDC_KEY)));

    assertThat(response.getHeader(RequestId.HEADER)).hasSize(36).isEqualTo(seen.get());
  }

  @Test
  void removesTheIdEvenWhenTheRequestFails() {
    assertThatThrownBy(() ->
            filter.doFilter(
                request,
                response,
                (req, res) -> {
                  throw new ServletException("failed");
                }))
        .isInstanceOf(ServletException.class);
    assertThat(MDC.get(RequestId.MDC_KEY)).isNull();
  }

  @Test
  void isAddedToWebServicesOnly() {
    var configuration = AutoConfigurations.of(WebAutoConfiguration.class);

    new WebApplicationContextRunner()
        .withConfiguration(configuration)
        .run(context -> assertThat(context).hasBean("requestIdFilter"));
    new ApplicationContextRunner()
        .withConfiguration(configuration)
        .run(context -> assertThat(context).doesNotHaveBean("requestIdFilter"));
  }
}
