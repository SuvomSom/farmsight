package com.farmsight.identity.setup;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The first Super Admin. Used only while there is none, so changing it later does nothing.
 *
 * @param password made by {@code deploy/scripts/init-env.sh} and kept in {@code .env}
 */
@ConfigurationProperties("farmsight.super-admin")
public record SuperAdminSettings(String username, String email, String password) {}
