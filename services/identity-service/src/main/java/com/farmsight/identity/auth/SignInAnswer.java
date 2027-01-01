package com.farmsight.identity.auth;

import java.time.Instant;

/** Renew the token before it expires, or the user must sign in again. */
record SignInAnswer(String token, Instant expiresAt) {}
