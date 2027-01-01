package com.farmsight.identity.auth;

import com.farmsight.identity.user.Role;
import com.farmsight.identity.user.UserRules;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record SignUpForm(
    @NotNull @Pattern(regexp = UserRules.USERNAME, message = UserRules.USERNAME_HELP)
        String username,
    @NotBlank @Size(max = UserRules.LONGEST_NAME) String fullName,
    @NotBlank @Email @Size(max = UserRules.LONGEST_EMAIL) String email,
    @NotNull @Pattern(regexp = UserRules.PHONE, message = UserRules.PHONE_HELP) String phone,
    @NotNull String password,
    @NotNull Role requestedRole) {}
