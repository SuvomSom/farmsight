package com.farmsight.identity.passwordreset;

import com.farmsight.identity.error.ApiException;
import com.farmsight.identity.user.UserRules;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth/password-reset")
class PasswordResetController {

  private final ResetMailer mailer;
  private final PasswordResetService service;

  PasswordResetController(ResetMailer mailer, PasswordResetService service) {
    this.mailer = mailer;
    this.service = service;
  }

  /** Always gives the same answer, so nobody can find out which addresses have an account. */
  @PostMapping
  @ResponseStatus(HttpStatus.ACCEPTED)
  void askForCode(@Valid @RequestBody AskForm form) {
    try {
      mailer.sendCode(form.email());
    } catch (TaskRejectedException e) {
      throw new ApiException(
          HttpStatus.SERVICE_UNAVAILABLE, "TOO_BUSY", "Please try again in a minute.");
    }
  }

  @PostMapping("/confirm")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void setNewPassword(@Valid @RequestBody ConfirmForm form) {
    service.setNewPassword(form.email(), form.resetCode(), form.newPassword());
  }

  record AskForm(@NotBlank @Email @Size(max = UserRules.LONGEST_EMAIL) String email) {}

  /** The names contain "resetCode" and "password", which the log masking recognizes. */
  record ConfirmForm(
      @NotNull String email,
      @NotNull @Size(max = 20) String resetCode,
      @NotNull String newPassword) {}
}
