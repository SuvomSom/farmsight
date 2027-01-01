package com.farmsight.identity.error;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** A refusal that the caller should understand. The screens react to the code, not to the text. */
public class ApiException extends RuntimeException {

  private final HttpStatus status;
  private final String code;
  private final Map<String, String> fields;

  public ApiException(HttpStatus status, String code, String message) {
    this(status, code, message, Map.of());
  }

  private ApiException(HttpStatus status, String code, String message, Map<String, String> fields) {
    super(message);
    this.status = status;
    this.code = code;
    this.fields = fields;
  }

  public static ApiException invalidField(String field, String message) {
    return invalidFields(Map.of(field, message));
  }

  static ApiException invalidFields(Map<String, String> fields) {
    return new ApiException(
        HttpStatus.BAD_REQUEST, "INVALID_FIELDS", "Some fields are not valid.", fields);
  }

  HttpStatus status() {
    return status;
  }

  String code() {
    return code;
  }

  Map<String, String> fields() {
    return fields;
  }
}
