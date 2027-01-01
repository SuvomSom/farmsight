package com.farmsight.common.web;

import com.farmsight.common.logging.RequestId;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/** Gives every HTTP request an ID, or continues the one it came with, and returns it. */
public class RequestIdFilter extends OncePerRequestFilter {

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    var requestId = RequestId.acceptOrNew(request.getHeader(RequestId.HEADER));
    response.setHeader(RequestId.HEADER, requestId);
    // Threads are reused, so the ID must be removed or the next request would inherit it.
    try (var ignored = MDC.putCloseable(RequestId.MDC_KEY, requestId)) {
      chain.doFilter(request, response);
    }
  }
}
