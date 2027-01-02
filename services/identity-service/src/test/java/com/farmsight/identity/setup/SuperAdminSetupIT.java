package com.farmsight.identity.setup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.farmsight.identity.farm.Farms;
import com.farmsight.identity.support.ApiTest;
import com.farmsight.identity.user.Passwords;
import com.farmsight.identity.user.Users;
import java.util.Collections;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionOperations;

/** Each test starts without users, like a new installation. */
class SuperAdminSetupIT extends ApiTest {

  @Autowired private Users users;
  @Autowired private Farms farms;
  @Autowired private Passwords passwords;
  @Autowired private TransactionOperations transaction;

  @Test
  void theFirstStartCreatesASuperAdminWhoCanApproveOthers() {
    start(PASSWORD);

    var id = createUser("rahim", "OWNER", "PENDING");
    post(signIn("first-admin"), "/users/" + id + "/approve", null).expectStatus().isOk();
  }

  @Test
  void aLaterStartChangesNothingEvenWithAnotherPassword() {
    start(PASSWORD);
    start("a different password");

    assertThat(superAdmins()).isEqualTo(1);
    trySignIn("first-admin", PASSWORD).expectStatus().isOk();
  }

  @Test
  void anExistingSuperAdminWithAnotherNameIsEnough() {
    createUser("someone", "SUPER_ADMIN", "ACTIVE");

    start(PASSWORD);

    assertThat(superAdmins()).isEqualTo(1);
  }

  @Test
  void withoutAPasswordNobodyIsCreated() {
    start("");

    assertThat(superAdmins()).isZero();
  }

  @Test
  void aWeakPasswordStopsTheStart() {
    assertThatThrownBy(() -> start("short")).hasMessageContaining("SUPER_ADMIN_PASSWORD");

    assertThat(superAdmins()).isZero();
  }

  @Test
  void twoCopiesStartingAtTheSameMomentCreateOne() throws Exception {
    Callable<Boolean> copy =
        () -> {
          start(PASSWORD);
          return true;
        };

    simultaneously(Collections.nCopies(4, copy));

    assertThat(superAdmins()).isEqualTo(1);
  }

  /** What the service does each time it starts. */
  private void start(String password) {
    var settings = new SuperAdminSettings("First-Admin", "First-Admin@example.com", password);
    new SuperAdminSetup(settings, users, farms, passwords, transaction)
        .afterSingletonsInstantiated();
  }

  private long superAdmins() {
    return jdbc.sql("SELECT count(*) FROM users WHERE role = 'SUPER_ADMIN'")
        .query(Long.class)
        .single();
  }
}
