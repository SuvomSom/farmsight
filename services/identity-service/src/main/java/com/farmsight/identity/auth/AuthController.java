package com.farmsight.identity.auth;

import com.farmsight.identity.user.UserView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
class AuthController {

  private final SignUpService signUpService;
  private final SignInService signInService;
  private final Tokens tokens;

  AuthController(SignUpService signUpService, SignInService signInService, Tokens tokens) {
    this.signUpService = signUpService;
    this.signInService = signInService;
    this.tokens = tokens;
  }

  @PostMapping("/sign-up")
  @ResponseStatus(HttpStatus.CREATED)
  UserView signUp(@Valid @RequestBody SignUpForm form) {
    return UserView.of(signUpService.signUp(form));
  }

  @PostMapping("/sign-in")
  SignInAnswer signIn(@Valid @RequestBody SignInForm form) {
    return signInService.signIn(form);
  }

  @PostMapping("/renew")
  SignInAnswer renew(@AuthenticationPrincipal SignedInUser current) {
    return tokens.renew(current);
  }
}
