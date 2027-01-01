package com.farmsight.common.logging;

import org.springframework.boot.json.JsonWriter.MemberPath;
import org.springframework.boot.json.JsonWriter.Members;
import org.springframework.boot.logging.structured.StructuredLoggingJsonMembersCustomizer;

/**
 * Masks every value of every JSON log line, including stack traces. Spring Boot finds this class
 * through {@code META-INF/spring.factories}, because logging starts before any bean exists.
 */
public class MaskingLogCustomizer implements StructuredLoggingJsonMembersCustomizer<Object> {

  @Override
  public void customize(Members<Object> members) {
    members.applyingValueProcessor(MaskingLogCustomizer::mask);
  }

  private static Object mask(MemberPath path, Object value) {
    if (value != null && SensitiveData.isSensitiveName(path.name())) {
      return SensitiveData.MASK;
    }
    return switch (value) {
      case String text -> SensitiveData.mask(text);
      case Record object -> SensitiveData.mask(object.toString());
      case null, default -> value;
    };
  }
}
