package com.farmsight.identity.user;

/** Limits that the sign-up form and the profile form share. */
public final class UserRules {

  public static final String USERNAME = "[A-Za-z0-9._-]{3,30}";
  public static final String USERNAME_HELP =
      "Use 3 to 30 letters, numbers, dots, dashes or underscores.";
  public static final String PHONE = "\\+?[0-9]{10,15}";
  public static final String PHONE_HELP = "Use 10 to 15 digits, with or without a + in front.";
  public static final int LONGEST_NAME = 100;
  public static final int LONGEST_EMAIL = 254;

  private UserRules() {}
}
