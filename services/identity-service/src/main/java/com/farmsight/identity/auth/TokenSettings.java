package com.farmsight.identity.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * @param privateKey the file with the key that signs tokens
 * @param lifetime how long a token works. The gateway asks this service whether the user is still
 *     active, so a blocked user is stopped sooner
 * @param longestSession after this, the user must type the password again
 */
@ConfigurationProperties("farmsight.token")
public record TokenSettings(Resource privateKey, Duration lifetime, Duration longestSession) {}
