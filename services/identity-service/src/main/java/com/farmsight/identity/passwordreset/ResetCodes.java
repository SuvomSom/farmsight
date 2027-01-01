package com.farmsight.identity.passwordreset;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads and changes the {@code password_reset_codes} table. */
@Repository
class ResetCodes {

  record ResetCode(UUID id, String codeHash) {}

  private final JdbcClient jdbc;

  ResetCodes(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  int countInLastHour(UUID userId) {
    return jdbc.sql(
            """
            SELECT count(*) FROM password_reset_codes
            WHERE user_id = :userId AND created_at > now() - interval '1 hour'
            """)
        .param("userId", userId)
        .query(Integer.class)
        .single();
  }

  void add(UUID userId, String codeHash, Duration lifetime) {
    jdbc.sql(
            """
            INSERT INTO password_reset_codes (id, user_id, code_hash, expires_at)
            VALUES (:id, :userId, :codeHash, now() + :seconds * interval '1 second')
            """)
        .param("id", UUID.randomUUID())
        .param("userId", userId)
        .param("codeHash", codeHash)
        .param("seconds", lifetime.toSeconds())
        .update();
  }

  /** Only the newest code counts. The caller must hold the lock on the user. */
  Optional<ResetCode> findUsable(UUID userId, int mostAttempts) {
    return jdbc.sql(
            """
            SELECT id, code_hash FROM (
                SELECT * FROM password_reset_codes
                WHERE user_id = :userId
                ORDER BY created_at DESC
                LIMIT 1
            ) AS newest
            WHERE used_at IS NULL AND expires_at > now() AND failed_attempts < :mostAttempts
            """)
        .param("userId", userId)
        .param("mostAttempts", mostAttempts)
        .query(ResetCode.class)
        .optional();
  }

  void countFailedAttempt(UUID id) {
    jdbc.sql(
            """
            UPDATE password_reset_codes SET failed_attempts = failed_attempts + 1 WHERE id = :id
            """)
        .param("id", id)
        .update();
  }

  void markUsed(UUID id) {
    jdbc.sql("UPDATE password_reset_codes SET used_at = now() WHERE id = :id")
        .param("id", id)
        .update();
  }
}
