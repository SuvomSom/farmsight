package com.farmsight.identity.auth;

import com.farmsight.identity.user.User;
import java.time.Instant;

/**
 * The person behind a request, as saved in the database now and not as the token remembers them.
 *
 * @param signedInAt when they last typed their password
 */
public record SignedInUser(User user, Instant signedInAt) {}
