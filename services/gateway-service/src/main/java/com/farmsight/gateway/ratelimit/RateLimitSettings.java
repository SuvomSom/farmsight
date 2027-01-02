package com.farmsight.gateway.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param forms requests a minute from one network address to all the public forms together. Kept
 *     low, because this is where passwords and codes are guessed
 * @param requests requests a minute for everything else, for each signed-in user
 */
@ConfigurationProperties("farmsight.rate-limit")
public record RateLimitSettings(int forms, int requests) {}
