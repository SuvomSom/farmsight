package com.farmsight.gateway.ratelimit;

import com.farmsight.gateway.error.TooManyRequestsException;
import com.github.benmanes.caffeine.cache.Ticker;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Refuses callers who send too much, before their request reaches a service. */
public class RateLimitFilter extends OncePerRequestFilter {

  private final RequestMatcher forms;
  private final RequestCounter formCounter;
  private final RequestCounter requestCounter;
  private final HandlerExceptionResolver errors;

  public RateLimitFilter(
      RequestMatcher forms,
      RateLimitSettings limits,
      Ticker ticker,
      HandlerExceptionResolver errors) {
    this.forms = forms;
    this.formCounter = new RequestCounter(limits.forms(), ticker);
    this.requestCounter = new RequestCounter(limits.requests(), ticker);
    this.errors = errors;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (isAllowed(request)) {
      chain.doFilter(request, response);
    } else {
      errors.resolveException(request, response, null, new TooManyRequestsException());
    }
  }

  private boolean isAllowed(HttpServletRequest request) {
    // By address even with a token, or a signed-in user could guess other people's passwords.
    if (forms.matches(request)) {
      return formCounter.allows(request.getRemoteAddr());
    }
    // People in one office share an address, so signed-in users are counted one by one.
    return SecurityContextHolder.getContext().getAuthentication()
            instanceof JwtAuthenticationToken user
        ? requestCounter.allows("user " + user.getName())
        : requestCounter.allows("address " + request.getRemoteAddr());
  }
}
