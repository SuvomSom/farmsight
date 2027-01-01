package com.farmsight.identity.passwordreset;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Makes and sends the code in the background. The caller gets an answer before any of it starts, so
 * neither the answer nor its speed tells whether the address has an account.
 */
@Component
class ResetMailer {

  private static final Logger log = LoggerFactory.getLogger(ResetMailer.class);

  private final PasswordResetService service;
  private final JavaMailSender mail;
  private final String from;

  ResetMailer(
      PasswordResetService service,
      JavaMailSender mail,
      @Value("${farmsight.mail.from}") String from) {
    this.service = service;
    this.mail = mail;
    this.from = from;
  }

  @Async
  void sendCode(String email) {
    service.createCode(email).ifPresent(code -> send(email, code));
  }

  private void send(String email, String code) {
    var message = new SimpleMailMessage();
    message.setFrom(from);
    message.setTo(email);
    message.setSubject("Your FarmSight code");
    message.setText(
        """
        Your code for setting a new FarmSight password is:

        %s

        It works for %d minutes. If you didn't ask for it, you can ignore this email.
        """
            .formatted(code, PasswordResetService.CODE_LIFETIME.toMinutes()));
    try {
      mail.send(message);
    } catch (MailException e) {
      log.error("A password reset email could not be sent. The user can ask for another code.", e);
    }
  }
}
