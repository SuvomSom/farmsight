package com.farmsight.common.logging;

import java.util.regex.Pattern;

/**
 * Hides private values in text before it is logged. This is a safety net for mistakes. It can't
 * recognize every secret, so passwords and bank details must still never be logged on purpose.
 */
public final class SensitiveData {

  static final String MASK = "***";

  private static final String NAMES =
      "(?:password|passwd|secret|token|authorization|account_?number|reset_?code)";

  private static final Pattern SENSITIVE_NAME = Pattern.compile("(?i)" + NAMES);

  /**
   * Matches {@code password=x}, {@code "accountNumber":"x"} and {@code Authorization: Bearer x}.
   */
  private static final Pattern NAMED_VALUE =
      Pattern.compile(
          "(?i)("
              + NAMES
              + "\\w{0,20}\\\\?\"?\\s{0,3}[=:]\\s{0,3})"
              + "(?:\\\\?\"[^\"]*\"|(?:(?:Bearer|Basic)\\s+)?[^\\s\",;)}\\]]+)");

  private static final Pattern SIGNED_TOKEN = Pattern.compile("\\beyJ[\\w-]+\\.[\\w-]+\\.[\\w-]*");

  private static final Pattern EMAIL =
      Pattern.compile("(?<![\\w.+-])([\\w.+-])[\\w.+-]{0,63}@([\\w-]+(?:\\.[\\w-]+)+)");

  /** Phone, account and card numbers. The parts of a UUID are not touched. */
  private static final Pattern LONG_NUMBER =
      Pattern.compile("(?<![\\w.-])\\+?\\d{10,19}(?![\\w-])");

  private SensitiveData() {}

  static boolean isSensitiveName(String name) {
    return name != null && SENSITIVE_NAME.matcher(name).find();
  }

  public static String mask(String text) {
    var masked = NAMED_VALUE.matcher(text).replaceAll("$1" + MASK);
    masked = SIGNED_TOKEN.matcher(masked).replaceAll(MASK);
    masked = EMAIL.matcher(masked).replaceAll("$1" + MASK + "@$2");
    return LONG_NUMBER.matcher(masked).replaceAll(MASK);
  }
}
