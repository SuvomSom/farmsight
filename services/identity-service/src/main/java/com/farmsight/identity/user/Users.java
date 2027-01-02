package com.farmsight.identity.user;

import com.farmsight.identity.error.ApiException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads and changes the {@code users} table. */
@Repository
public class Users {

  private final JdbcClient jdbc;

  Users(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /** Usernames and emails are saved in small letters, so "Rahim" and "rahim" are one person. */
  public static String normalize(String usernameOrEmail) {
    return usernameOrEmail.strip().toLowerCase(Locale.ROOT);
  }

  public Optional<User> find(UUID id) {
    return jdbc.sql("SELECT * FROM users WHERE id = :id")
        .param("id", id)
        .query(User.class)
        .optional();
  }

  public Optional<User> findByUsername(String username) {
    return jdbc.sql("SELECT * FROM users WHERE username = :username")
        .param("username", normalize(username))
        .query(User.class)
        .optional();
  }

  public Optional<User> findByEmail(String email) {
    return jdbc.sql("SELECT * FROM users WHERE email = :email")
        .param("email", normalize(email))
        .query(User.class)
        .optional();
  }

  /** Until the transaction ends, nobody else can change this user. */
  public Optional<User> findAndLock(UUID id, UUID farmId) {
    return jdbc.sql("SELECT * FROM users WHERE id = :id AND farm_id = :farmId FOR UPDATE")
        .param("id", id)
        .param("farmId", farmId)
        .query(User.class)
        .optional();
  }

  /** Locked in the order of their IDs, so two transactions can't wait for each other forever. */
  public List<User> findAndLockActiveSuperAdmins(UUID farmId) {
    return jdbc.sql(
            """
            SELECT * FROM users
            WHERE farm_id = :farmId AND role = 'SUPER_ADMIN' AND status = 'ACTIVE'
            ORDER BY id
            FOR UPDATE
            """)
        .param("farmId", farmId)
        .query(User.class)
        .list();
  }

  /** Newest first. Without a status it returns everyone. */
  public List<User> list(UUID farmId, UserStatus status) {
    return jdbc.sql(
            """
            SELECT * FROM users
            WHERE farm_id = :farmId AND (:status::text IS NULL OR status = :status)
            ORDER BY created_at DESC, id
            """)
        .param("farmId", farmId)
        .param("status", status == null ? null : status.name())
        .query(User.class)
        .list();
  }

  public User addPending(
      UUID farmId,
      String username,
      String fullName,
      String email,
      String phone,
      String passwordHash,
      Role requestedRole) {
    return refusingTakenNames(() ->
        jdbc.sql(
                """
                INSERT INTO users (id, farm_id, username, full_name, email, phone,
                                   password_hash, requested_role, status)
                VALUES (:id, :farmId, :username, :fullName, :email, :phone,
                        :passwordHash, :requestedRole, 'PENDING')
                RETURNING *
                """)
            .param("id", UUID.randomUUID())
            .param("farmId", farmId)
            .param("username", normalize(username))
            .param("fullName", fullName.strip())
            .param("email", normalize(email))
            .param("phone", phone)
            .param("passwordHash", passwordHash)
            .param("requestedRole", requestedRole.name())
            .query(User.class)
            .single());
  }

  public boolean hasSuperAdmin(UUID farmId) {
    return jdbc.sql(
            "SELECT EXISTS (SELECT 1 FROM users WHERE farm_id = :farmId AND role = 'SUPER_ADMIN')")
        .param("farmId", farmId)
        .query(Boolean.class)
        .single();
  }

  /** Nobody requested or approved this account, so those columns stay empty. */
  public User addSuperAdmin(UUID farmId, String username, String email, String passwordHash) {
    return jdbc.sql(
            """
            INSERT INTO users (id, farm_id, username, full_name, email, phone, password_hash,
                               role, status)
            VALUES (:id, :farmId, :username, 'Super Admin', :email, '', :passwordHash,
                    'SUPER_ADMIN', 'ACTIVE')
            RETURNING *
            """)
        .param("id", UUID.randomUUID())
        .param("farmId", farmId)
        .param("username", normalize(username))
        .param("email", normalize(email))
        .param("passwordHash", passwordHash)
        .query(User.class)
        .single();
  }

  public User updateProfile(UUID id, String fullName, String email, String phone) {
    return refusingTakenNames(() ->
        jdbc.sql(
                """
                UPDATE users SET full_name = :fullName, email = :email, phone = :phone
                WHERE id = :id
                RETURNING *
                """)
            .param("id", id)
            .param("fullName", fullName.strip())
            .param("email", normalize(email))
            .param("phone", phone)
            .query(User.class)
            .single());
  }

  public User decide(UUID id, UserStatus status, Role role, UUID decidedBy) {
    return jdbc.sql(
            """
            UPDATE users
            SET status = :status, role = :role, decided_by = :decidedBy, decided_at = now()
            WHERE id = :id
            RETURNING *
            """)
        .param("id", id)
        .param("status", status.name())
        .param("role", role == null ? null : role.name())
        .param("decidedBy", decidedBy)
        .query(User.class)
        .single();
  }

  public User updateAccess(UUID id, UserStatus status, Role role) {
    return jdbc.sql("UPDATE users SET status = :status, role = :role WHERE id = :id RETURNING *")
        .param("id", id)
        .param("status", status.name())
        .param("role", role.name())
        .query(User.class)
        .single();
  }

  public void updatePassword(UUID id, String passwordHash) {
    jdbc.sql(
            """
            UPDATE users
            SET password_hash = :passwordHash, password_version = password_version + 1
            WHERE id = :id
            """)
        .param("id", id)
        .param("passwordHash", passwordHash)
        .update();
  }

  /** Returns the path of the photo that was replaced, if there was one. */
  public Optional<String> replacePhoto(UUID id, String path) {
    return jdbc.sql(
            """
            UPDATE users SET photo_path = :path WHERE id = :id
            RETURNING old.photo_path
            """)
        .param("id", id)
        .param("path", path)
        .query((row, number) -> Optional.ofNullable(row.getString(1)))
        .single();
  }

  /** The database decides, because two requests could both find the name free before saving it. */
  private static User refusingTakenNames(Supplier<User> save) {
    try {
      return save.get();
    } catch (DuplicateKeyException e) {
      if (String.valueOf(e.getMessage()).contains("users_email_key")) {
        throw new ApiException(
            HttpStatus.CONFLICT, "EMAIL_TAKEN", "An account with this email already exists.");
      }
      throw new ApiException(
          HttpStatus.CONFLICT, "USERNAME_TAKEN", "This username is already used.");
    }
  }
}
