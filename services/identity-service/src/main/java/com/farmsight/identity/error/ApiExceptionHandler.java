package com.farmsight.identity.error;

import java.util.TreeMap;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Answers every error in the standard "problem detail" form (RFC 9457), plus a code. */
@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  @ExceptionHandler
  ResponseEntity<Object> refuse(ApiException refusal) {
    var problem = ProblemDetail.forStatusAndDetail(refusal.status(), refusal.getMessage());
    problem.setProperty("code", refusal.code());
    if (!refusal.fields().isEmpty()) {
      problem.setProperty("fields", refusal.fields());
    }
    return ResponseEntity.status(refusal.status()).body(problem);
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException invalid,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    var fields = new TreeMap<String, String>();
    for (var error : invalid.getFieldErrors()) {
      fields.putIfAbsent(error.getField(), error.getDefaultMessage());
    }
    return refuse(ApiException.invalidFields(fields));
  }
}
