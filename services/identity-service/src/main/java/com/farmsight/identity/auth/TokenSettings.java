package com.farmsight.identity.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * @param privateKey the file with the key that signs tokens
 * @param lifetime how long a token works. Other services don't ask whether a user was blocked, so
 *     this is also the longest time a blocked user could still reach them
 * @param longestSession after this, the user must type the password again
 */
@ConfigurationProperties("farmsight.token")
public record TokenSettings(Resource privateKey, Duration lifetime, Duration longestSession) {}
