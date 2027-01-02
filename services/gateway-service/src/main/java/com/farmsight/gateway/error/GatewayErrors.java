package com.farmsight.gateway.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** The gateway's own refusals, in the same form as those of the services behind it. */
@RestControllerAdvice
class GatewayErrors extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GatewayErrors.class);

  @ExceptionHandler
  ResponseEntity<ProblemDetail> signInNeeded(AuthenticationException refusal) {
    return answer(
        HttpStatus.UNAUTHORIZED,
        "SIGN_IN_NEEDED",
        "Please sign in.",
        HttpHeaders.WWW_AUTHENTICATE,
        "Bearer");
  }

  @ExceptionHandler
  ResponseEntity<ProblemDetail> tooManyRequests(TooManyRequestsException refusal) {
    return answer(
        HttpStatus.TOO_MANY_REQUESTS,
        "TOO_MANY_REQUESTS",
        "Too many requests. Please try again in a minute.",
        HttpHeaders.RETRY_AFTER,
        "60");
  }

  @ExceptionHandler({ServiceUnavailableException.class, ResourceAccessException.class})
  ResponseEntity<ProblemDetail> serviceUnavailable(Exception failure) {
    log.warn("A service does not answer", failure);
    return answer(
        HttpStatus.SERVICE_UNAVAILABLE,
        "SERVICE_UNAVAILABLE",
        "This part of FarmSight is not available. Please try again soon.",
        HttpHeaders.RETRY_AFTER,
        "5");
  }

  /** The screens react to the code, not to the text. */
  private static ResponseEntity<ProblemDetail> answer(
      HttpStatus status, String code, String detail, String header, String value) {
    var problem = ProblemDetail.forStatusAndDetail(status, detail);
    problem.setProperty("code", code);
    return ResponseEntity.status(status).header(header, value).body(problem);
  }
}
