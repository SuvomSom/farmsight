package com.farmsight.identity.user;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A row of {@code users}.
 *
 * @param role empty until a Super Admin approves the account
 * @param passwordVersion goes up when the password changes, which makes older tokens useless
 */
public record User(
    UUID id,
    UUID farmId,
    String username,
    String fullName,
    String email,
    String phone,
    String passwordHash,
    int passwordVersion,
    Role requestedRole,
    Role role,
    UserStatus status,
    String photoPath,
    OffsetDateTime createdAt) {

  public boolean isActive() {
    return status == UserStatus.ACTIVE;
  }

  public boolean isActiveSuperAdmin() {
    return isActive() && role == Role.SUPER_ADMIN;
  }
}
