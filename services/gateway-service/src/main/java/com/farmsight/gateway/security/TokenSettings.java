package com.farmsight.gateway.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * @param publicKey the file with the key that checks tokens
 * @param rememberAnswer how long identity's answer about a user is used again. It is also the
 *     longest time a blocked user can still get through
 */
@ConfigurationProperties("farmsight.token")
public record TokenSettings(Resource publicKey, Duration rememberAnswer) {}
