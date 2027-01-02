package com.farmsight.identity.demo;

import com.farmsight.identity.auth.SignedInUser;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Only for Super Admins. Without demo mode this class is not created, so its addresses answer "not
 * found".
 */
@RestController
@RequestMapping("/demo")
@ConditionalOnBooleanProperty("farmsight.demo.enabled")
class DemoController {

  private final SampleData sampleData;

  DemoController(SampleData sampleData) {
    this.sampleData = sampleData;
  }

  /** The screens ask this to decide whether to show the reset button. */
  @GetMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void isOn() {}

  @PostMapping("/reset")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void reset(@AuthenticationPrincipal SignedInUser admin) {
    sampleData.reset(admin.user());
  }
}
