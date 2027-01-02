package com.farmsight.identity.demo;

import com.farmsight.identity.profile.PhotoStore;
import com.farmsight.identity.user.Passwords;
import com.farmsight.identity.user.User;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/** Puts the sample users back. Exists only in demo mode. */
@Component
@ConditionalOnBooleanProperty("farmsight.demo.enabled")
class SampleData {

  private static final Logger audit = LoggerFactory.getLogger("audit");

  private final DemoSettings settings;
  private final JdbcClient jdbc;
  private final Passwords passwords;
  private final PhotoStore photos;
  private final TransactionOperations transaction;

  SampleData(
      DemoSettings settings,
      JdbcClient jdbc,
      Passwords passwords,
      PhotoStore photos,
      TransactionOperations transaction) {
    this.settings = settings;
    this.jdbc = jdbc;
    this.passwords = passwords;
    this.photos = photos;
    this.transaction = transaction;
    audit.warn("Demo mode is on: a Super Admin can delete every account that is not a sample");
  }

  /** Everyone except the first Super Admin is deleted, and then the sample users are added. */
  void reset(User admin) {
    // Hashing is slow on purpose, so it happens once and before anyone has to wait for the lock.
    var hash = passwords.hash(settings.password());
    var oldPhotos = transaction.execute(status -> replaceUsers(admin.farmId(), hash));
    // Only now, because a failed reset keeps the users and they still need their photos.
    oldPhotos.forEach(photos::delete);
    audit.info("Sample data reset by {}", admin.id());
  }

  private List<String> replaceUsers(UUID farmId, String hash) {
    // Nobody can sign up or change a user until this is done. Reading still works.
    jdbc.sql("LOCK TABLE users IN EXCLUSIVE MODE").update();
    var oldPhotos =
        jdbc.sql(
                """
                DELETE FROM users WHERE farm_id = :farmId AND requested_role IS NOT NULL
                RETURNING photo_path
                """)
            .param("farmId", farmId)
            .query((row, number) -> row.getString(1))
            .list();
    var firstAdmin = restoreFirstSuperAdmin(farmId);
    for (var user : SampleUser.ALL) {
      add(user, farmId, hash, firstAdmin);
    }
    return oldPhotos.stream().filter(Objects::nonNull).toList();
  }

  /**
   * The only user who never requested a role. Someone who got the role during a demo could have
   * blocked them, and then nobody could approve anyone after the reset.
   */
  private UUID restoreFirstSuperAdmin(UUID farmId) {
    return jdbc.sql(
            """
            UPDATE users SET role = 'SUPER_ADMIN', status = 'ACTIVE'
            WHERE farm_id = :farmId AND requested_role IS NULL
            RETURNING id
            """)
        .param("farmId", farmId)
        .query(UUID.class)
        .single();
  }

  private void add(SampleUser user, UUID farmId, String hash, UUID firstAdmin) {
    jdbc.sql(
            """
            INSERT INTO users (id, farm_id, username, full_name, email, phone, password_hash,
                               requested_role, role, status, decided_by, decided_at)
            VALUES (:id, :farmId, :username, :fullName, :email, :phone, :hash,
                    :requestedRole, :role, :status, :decidedBy,
                    CASE WHEN :approved THEN now() END)
            """)
        .param("id", user.id())
        .param("farmId", farmId)
        .param("username", user.username())
        .param("fullName", user.fullName())
        .param("email", user.email())
        .param("phone", user.phone())
        .param("hash", hash)
        .param("requestedRole", user.requestedRole().name())
        .param("role", user.isApproved() ? user.requestedRole().name() : null)
        .param("status", user.status().name())
        .param("decidedBy", user.isApproved() ? firstAdmin : null)
        .param("approved", user.isApproved())
        .update();
  }
}
