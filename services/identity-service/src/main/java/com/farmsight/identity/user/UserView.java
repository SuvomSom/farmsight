package com.farmsight.identity.user;

import java.time.OffsetDateTime;
import java.util.UUID;

/** What the screens may see of a user. The password hash and file path are left out. */
public record UserView(
    UUID id,
    String username,
    String fullName,
    String email,
    String phone,
    Role requestedRole,
    Role role,
    UserStatus status,
    boolean hasPhoto,
    OffsetDateTime createdAt) {

  public static UserView of(User user) {
    return new UserView(
        user.id(),
        user.username(),
        user.fullName(),
        user.email(),
        user.phone(),
        user.requestedRole(),
        user.role(),
        user.status(),
        user.photoPath() != null,
        user.createdAt());
  }
}
