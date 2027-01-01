package com.farmsight.identity.profile;

import com.farmsight.identity.user.UserRules;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * @param currentPassword needed only when the email changes
 */
record ProfileForm(
    @NotBlank @Size(max = UserRules.LONGEST_NAME) String fullName,
    @NotBlank @Email @Size(max = UserRules.LONGEST_EMAIL) String email,
    @NotNull @Pattern(regexp = UserRules.PHONE, message = UserRules.PHONE_HELP) String phone,
    String currentPassword) {}
