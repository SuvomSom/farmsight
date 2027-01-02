package com.farmsight.gateway.error;

import org.springframework.security.core.AuthenticationException;

/** Nobody knows whether the user may come in, because identity-service does not answer. */
public class ServiceUnavailableException extends AuthenticationException {

  public ServiceUnavailableException(Throwable cause) {
    super("identity-service does not answer", cause);
  }
}
