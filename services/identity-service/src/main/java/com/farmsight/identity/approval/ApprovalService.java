package com.farmsight.identity.approval;

import com.farmsight.identity.error.ApiException;
import com.farmsight.identity.user.Role;
import com.farmsight.identity.user.User;
import com.farmsight.identity.user.UserStatus;
import com.farmsight.identity.user.Users;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What a Super Admin can do with accounts. Each action is refused if the status doesn't fit. */
@Service
@Transactional
class ApprovalService {

  private static final Logger audit = LoggerFactory.getLogger("audit");

  private final Users users;

  ApprovalService(Users users) {
    this.users = users;
  }

  User approve(User admin, UUID userId) {
    var user = lock(admin, userId, UserStatus.PENDING);
    audit.info("User {} approved by {} as {}", userId, admin.id(), user.requestedRole());
    return users.decide(userId, UserStatus.ACTIVE, user.requestedRole(), admin.id());
  }

  User reject(User admin, UUID userId) {
    lock(admin, userId, UserStatus.PENDING);
    audit.info("User {} rejected by {}", userId, admin.id());
    return users.decide(userId, UserStatus.REJECTED, null, admin.id());
  }

  User block(User admin, UUID userId) {
    var user = lockKeepingASuperAdmin(admin, userId);
    audit.info("User {} blocked by {}", userId, admin.id());
    return users.updateAccess(userId, UserStatus.BLOCKED, user.role());
  }

  User unblock(User admin, UUID userId) {
    var user = lock(admin, userId, UserStatus.BLOCKED);
    audit.info("User {} unblocked by {}", userId, admin.id());
    return users.updateAccess(userId, UserStatus.ACTIVE, user.role());
  }

  User changeRole(User admin, UUID userId, Role role) {
    var user =
        role == Role.SUPER_ADMIN
            ? lock(admin, userId, UserStatus.ACTIVE)
            : lockKeepingASuperAdmin(admin, userId);
    audit.info("Role of user {} changed by {}: {} to {}", userId, admin.id(), user.role(), role);
    return users.updateAccess(userId, UserStatus.ACTIVE, role);
  }

  /**
   * For actions that could remove the last active Super Admin. All of them are locked first, so two
   * who block each other at the same moment go one after the other, and the second is refused.
   */
  private User lockKeepingASuperAdmin(User admin, UUID userId) {
    var superAdmins = users.findAndLockActiveSuperAdmins(admin.farmId());
    var user = lock(admin, userId, UserStatus.ACTIVE);
    if (user.isActiveSuperAdmin() && superAdmins.size() == 1) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "LAST_SUPER_ADMIN",
          "This is the last active Super Admin. Give someone else the role first.");
    }
    return user;
  }

  /** A user of another farm gives the same answer as one that doesn't exist. */
  private User lock(User admin, UUID userId, UserStatus expected) {
    var user =
        users
            .findAndLock(userId, admin.farmId())
            .orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "There is no such user."));
    if (user.status() != expected) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "WRONG_STATUS",
          "This can't be done while the account is " + user.status() + ".");
    }
    return user;
  }
}
