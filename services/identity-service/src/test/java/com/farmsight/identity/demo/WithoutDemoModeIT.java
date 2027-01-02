package com.farmsight.identity.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.farmsight.identity.support.ApiTest;
import org.junit.jupiter.api.Test;

/** Demo mode is off unless someone turns it on, so this runs with the normal settings. */
class WithoutDemoModeIT extends ApiTest {

  @Test
  void theAddressesDoNotExistEvenForASuperAdmin() {
    var id = createUser("rahim", "INVESTOR", "ACTIVE");
    var admin = tokenFor("admin", "SUPER_ADMIN");

    get(admin, "/demo").expectStatus().isNotFound();
    post(admin, "/demo/reset", null).expectStatus().isNotFound();

    assertThat(column(id, "status")).isEqualTo("ACTIVE");
  }
}
