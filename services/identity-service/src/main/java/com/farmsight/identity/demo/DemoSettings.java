package com.farmsight.identity.demo;

import com.farmsight.identity.user.Passwords;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param enabled adds the reset, which deletes every account that is not a sample. Never for a real
 *     farm
 * @param password of every sample user. Made by {@code deploy/scripts/init-env.sh} and kept in
 *     {@code .env}
 */
@ConfigurationProperties("farmsight.demo")
public record DemoSettings(boolean enabled, String password) {

  public DemoSettings {
    if (enabled) {
      for (var user : SampleUser.ALL) {
        Passwords.problemWith(password, user.username())
            .ifPresent(problem -> {
              throw new IllegalStateException("SAMPLE_USER_PASSWORD can't be used. " + problem);
            });
      }
    }
  }
}
