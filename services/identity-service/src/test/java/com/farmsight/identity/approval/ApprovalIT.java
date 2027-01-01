package com.farmsight.identity.approval;

import static org.assertj.core.api.Assertions.assertThat;

import com.farmsight.identity.support.ApiTest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

class ApprovalIT extends ApiTest {

  private UUID adminId;
  private String admin;

  @BeforeEach
  void signInAsSuperAdmin() {
    adminId = createUser("admin", "SUPER_ADMIN", "ACTIVE");
    admin = signIn("admin");
  }

  @Test
  void approvingGivesTheRequestedRoleAndRecordsWhoDecided() {
    var id = createUser("rahim", "INVESTOR", "PENDING");

    act("approve", id)
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.status")
        .isEqualTo("ACTIVE")
        .jsonPath("$.role")
        .isEqualTo("INVESTOR");

    trySignIn("rahim", PASSWORD).expectStatus().isOk();
    assertThat(column(id, "decided_by")).isEqualTo(adminId.toString());
    assertThat(column(id, "decided_at")).isNotNull();
  }

  @Test
  void aRejectedUserGetsNoRole() {
    var id = createUser("rahim", "INVESTOR", "PENDING");

    act("reject", id).expectStatus().isOk();

    assertThat(column(id, "status")).isEqualTo("REJECTED");
    assertThat(column(id, "role")).isNull();
  }

  @Test
  void blockingWorksAtOnceEvenForSomeoneWhoIsSignedIn() {
    var id = createUser("rahim", "INVESTOR", "ACTIVE");
    var token = signIn("rahim");
    get(token, "/users/me").expectStatus().isOk();

    act("block", id).expectStatus().isOk();

    get(token, "/users/me").expectStatus().isUnauthorized();
    post(token, "/auth/renew", null).expectStatus().isUnauthorized();
  }

  @Test
  void unblockingGivesTheSameRoleBack() {
    var id = createUser("rahim", "INVESTOR", "BLOCKED");

    act("unblock", id).expectStatus().isOk().expectBody().jsonPath("$.role").isEqualTo("INVESTOR");

    trySignIn("rahim", PASSWORD).expectStatus().isOk();
  }

  @ParameterizedTest
  @CsvSource({
    "approve, ACTIVE", "approve, REJECTED", "approve, BLOCKED",
    "reject, ACTIVE", "reject, REJECTED", "reject, BLOCKED",
    "block, PENDING", "block, REJECTED", "block, BLOCKED",
    "unblock, PENDING", "unblock, REJECTED", "unblock, ACTIVE"
  })
  void anActionThatDoesNotFitTheStatusIsRefused(String action, String status) {
    var id = createUser("rahim", "INVESTOR", status);

    act(action, id)
        .expectStatus()
        .isEqualTo(409)
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("WRONG_STATUS");

    assertThat(column(id, "status")).isEqualTo(status);
  }

  @Test
  void aNewRoleWorksAtOnce() {
    var id = createUser("rahim", "MANAGER", "ACTIVE");
    var token = signIn("rahim");
    get(token, "/users").expectStatus().isForbidden();

    changeRole(id, "SUPER_ADMIN").expectStatus().isOk();
    get(token, "/users").expectStatus().isOk();

    changeRole(id, "STAFF").expectStatus().isOk();
    get(token, "/users").expectStatus().isForbidden();
  }

  @Test
  void onlyAnActiveUserCanGetAnotherRole() {
    var id = createUser("rahim", "MANAGER", "PENDING");

    changeRole(id, "OWNER").expectStatus().isEqualTo(409);

    assertThat(column(id, "role")).isNull();
  }

  @Test
  void theLastActiveSuperAdminStays() {
    createUser("old-admin", "SUPER_ADMIN", "BLOCKED");

    act("block", adminId)
        .expectStatus()
        .isEqualTo(409)
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("LAST_SUPER_ADMIN");
    changeRole(adminId, "OWNER").expectStatus().isEqualTo(409);

    assertThat(column(adminId, "status")).isEqualTo("ACTIVE");
    assertThat(column(adminId, "role")).isEqualTo("SUPER_ADMIN");
  }

  @Test
  void aSuperAdminCanBeBlockedWhileAnotherOneIsActive() {
    var second = createUser("second", "SUPER_ADMIN", "ACTIVE");

    act("block", second).expectStatus().isOk();
  }

  @RepeatedTest(10)
  void twoSuperAdminsBlockingEachOtherAtTheSameMomentLeaveOne() throws Exception {
    var secondId = createUser("second", "SUPER_ADMIN", "ACTIVE");
    var second = signIn("second");

    simultaneously(
        () -> statusOf(act("block", secondId)),
        () -> statusOf(post(second, "/users/" + adminId + "/block", null)));

    assertThat(
            jdbc.sql("SELECT count(*) FROM users WHERE role = 'SUPER_ADMIN' AND status = 'ACTIVE'")
                .query(Long.class)
                .single())
        .isEqualTo(1);
  }

  @Test
  void listsUsersWithoutPrivateDetailsAndFiltersByStatus() {
    createUser("rahim", "INVESTOR", "PENDING");
    createUser("karim", "STAFF", "ACTIVE");

    get(admin, "/users").expectBody().jsonPath("$.length()").isEqualTo(3);
    get(admin, "/users?status=PENDING")
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.length()")
        .isEqualTo(1)
        .jsonPath("$[0].username")
        .isEqualTo("rahim")
        .jsonPath("$[0].passwordHash")
        .doesNotExist();
  }

  @ParameterizedTest
  @ValueSource(strings = {"OWNER", "MANAGER", "INVESTOR", "STAFF"})
  void everyOtherRoleIsRefused(String role) {
    var token = tokenFor("karim", role);
    var id = createUser("rahim", "INVESTOR", "PENDING");

    get(token, "/users").expectStatus().isForbidden();
    for (var action : new String[] {"approve", "reject", "block", "unblock"}) {
      post(token, "/users/" + id + "/" + action, null).expectStatus().isForbidden();
    }
    put(token, "/users/" + id + "/role", Map.of("role", "OWNER")).expectStatus().isForbidden();

    assertThat(column(id, "status")).isEqualTo("PENDING");
  }

  @Test
  void aUserOfAnotherFarmLooksLikeOneThatDoesNotExist() {
    var otherFarm = UUID.randomUUID();
    var id = createUser("rahim", "INVESTOR", "PENDING");
    jdbc.sql("INSERT INTO farms (id, name) VALUES (:id, 'Other Farm')")
        .param("id", otherFarm)
        .update();
    try {
      jdbc.sql("UPDATE users SET farm_id = :farm WHERE id = :id")
          .param("farm", otherFarm)
          .param("id", id)
          .update();

      act("approve", id).expectStatus().isNotFound();
      changeRole(id, "STAFF").expectStatus().isNotFound();
      act("approve", UUID.randomUUID()).expectStatus().isNotFound();
      get(admin, "/users").expectBody().jsonPath("$.length()").isEqualTo(1);
    } finally {
      jdbc.sql("DELETE FROM users WHERE id = :id").param("id", id).update();
      jdbc.sql("DELETE FROM farms WHERE id = :id").param("id", otherFarm).update();
    }
  }

  private ResponseSpec act(String action, UUID userId) {
    return post(admin, "/users/" + userId + "/" + action, null);
  }

  private ResponseSpec changeRole(UUID userId, String role) {
    return put(admin, "/users/" + userId + "/role", Map.of("role", role));
  }
}
