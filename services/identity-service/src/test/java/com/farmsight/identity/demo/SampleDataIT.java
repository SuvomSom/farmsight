package com.farmsight.identity.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.farmsight.identity.support.ApiTest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(
    properties = {"farmsight.demo.enabled=true", "farmsight.demo.password=" + ApiTest.PASSWORD})
class SampleDataIT extends ApiTest {

  @Value("${farmsight.photos.directory}")
  private Path photos;

  private UUID adminId;
  private String admin;

  @BeforeEach
  void signInAsSuperAdmin() {
    adminId = createUser("admin", "SUPER_ADMIN", "ACTIVE");
    admin = signIn("admin");
  }

  @ParameterizedTest
  @CsvSource({
    "owner, OWNER",
    "manager, MANAGER",
    "investor1, INVESTOR",
    "investor2, INVESTOR",
    "investor3, INVESTOR",
    "staff, STAFF"
  })
  void afterAResetThereIsSomeoneForEachRole(String username, String role) {
    reset();

    get(signIn(username), "/users/me")
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.role")
        .isEqualTo(role);
  }

  @Test
  void someSampleUsersWaitAndOneIsBlocked() {
    reset();

    assertThat(usernames("PENDING")).containsExactlyInAnyOrder("applicant1", "applicant2");
    assertThat(usernames("BLOCKED")).containsExactly("former-staff");
  }

  @Test
  void aSecondResetUndoesEveryChangeAndGivesExactlyTheSameUsers() {
    reset();
    var before = sampleUsers();
    post(admin, "/users/" + idOf("applicant1") + "/approve", null).expectStatus().isOk();
    post(admin, "/users/" + idOf("owner") + "/block", null).expectStatus().isOk();
    put(admin, "/users/" + idOf("manager") + "/role", Map.of("role", "STAFF"))
        .expectStatus()
        .isOk();
    createUser("visitor", "INVESTOR", "ACTIVE");

    reset();

    assertThat(sampleUsers()).isEqualTo(before);
  }

  @Test
  void theFirstSuperAdminStaysAndIsStillSignedIn() {
    reset();

    get(admin, "/users/me").expectStatus().isOk();
    assertThat(column(idOf("staff"), "decided_by")).isEqualTo(adminId.toString());
  }

  @Test
  void theFirstSuperAdminGetsTheRoleBackWhenAnotherOneTookIt() {
    reset();
    var owner = idOf("owner");
    put(admin, "/users/" + owner + "/role", Map.of("role", "SUPER_ADMIN")).expectStatus().isOk();
    var other = signIn("owner");
    post(other, "/users/" + adminId + "/block", null).expectStatus().isOk();

    post(other, "/demo/reset", null).expectStatus().isNoContent();

    get(signIn("admin"), "/users").expectStatus().isOk();
    assertThat(column(owner, "role")).isEqualTo("OWNER");
  }

  @Test
  void photosOfDeletedUsersAreDeletedToo() throws Exception {
    var visitor = createUser("visitor", "INVESTOR", "ACTIVE");
    Files.createDirectories(photos);
    var deleted = Files.writeString(photos.resolve("visitor.png"), "photo");
    var kept = Files.writeString(photos.resolve("admin.png"), "photo");
    usePhoto(visitor, "visitor.png");
    usePhoto(adminId, "admin.png");

    reset();

    assertThat(deleted).doesNotExist();
    assertThat(kept).exists();
  }

  @Test
  void resetsAtTheSameMomentGoOneAfterTheOther() throws Exception {
    Callable<Integer> press = () -> statusOf(post(admin, "/demo/reset", null));

    assertThat(simultaneously(Collections.nCopies(4, press))).containsOnly(204);

    assertThat(sampleUsers()).hasSize(9);
  }

  @ParameterizedTest
  @ValueSource(strings = {"OWNER", "MANAGER", "INVESTOR", "STAFF"})
  void nobodyElseCanReset(String role) {
    var token = tokenFor("someone", role);

    post(token, "/demo/reset", null).expectStatus().isForbidden();

    assertThat(column(idOf("someone"), "role")).isEqualTo(role);
  }

  @Test
  void theScreensCanAskWhetherDemoModeIsOn() {
    get(admin, "/demo").expectStatus().isNoContent();
  }

  private void reset() {
    post(admin, "/demo/reset", null).expectStatus().isNoContent();
  }

  /** Everything that a reset must repeat. The times and the salted hash are new each time. */
  private List<Map<String, Object>> sampleUsers() {
    return jdbc.sql(
            """
            SELECT id, username, full_name, email, phone, requested_role, role, status,
                   decided_by, photo_path
            FROM users WHERE username <> 'admin' ORDER BY id
            """)
        .query()
        .listOfRows();
  }

  private List<String> usernames(String status) {
    return jdbc.sql("SELECT username FROM users WHERE status = :status")
        .param("status", status)
        .query(String.class)
        .list();
  }

  private UUID idOf(String username) {
    return jdbc.sql("SELECT id FROM users WHERE username = :username")
        .param("username", username)
        .query(UUID.class)
        .single();
  }

  private void usePhoto(UUID userId, String name) {
    jdbc.sql("UPDATE users SET photo_path = :name WHERE id = :id")
        .param("name", name)
        .param("id", userId)
        .update();
  }
}
