package com.farmsight.identity.auth;

import jakarta.validation.constraints.NotNull;

record SignInForm(@NotNull String username, @NotNull String password) {}
