package com.farmsight.identity.setup;

import com.farmsight.identity.farm.Farms;
import com.farmsight.identity.user.Passwords;
import com.farmsight.identity.user.Users;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Creates the first Super Admin. Nobody can apply for this role and only a Super Admin can give it,
 * so without this nobody could ever be approved.
 *
 * <p>It runs before the service accepts requests, so nobody can sign up with this username first.
 */
@Component
class SuperAdminSetup implements SmartInitializingSingleton {

  private static final Logger audit = LoggerFactory.getLogger("audit");

  private final SuperAdminSettings settings;
  private final Users users;
  private final Farms farms;
  private final Passwords passwords;
  private final TransactionOperations transaction;

  SuperAdminSetup(
      SuperAdminSettings settings,
      Users users,
      Farms farms,
      Passwords passwords,
      TransactionOperations transaction) {
    this.settings = settings;
    this.users = users;
    this.farms = farms;
    this.passwords = passwords;
    this.transaction = transaction;
  }

  @Override
  public void afterSingletonsInstantiated() {
    transaction.executeWithoutResult(status -> {
      var farmId = farms.farmForNewUsers();
      // During a release two copies can start together. The second waits here for the first.
      farms.lock(farmId);
      if (!users.hasSuperAdmin(farmId)) {
        create(farmId);
      }
    });
  }

  private void create(UUID farmId) {
    if (settings.password() == null || settings.password().isBlank()) {
      audit.warn("There is no Super Admin, so nobody can be approved. Set SUPER_ADMIN_PASSWORD.");
      return;
    }
    Passwords.problemWith(settings.password(), settings.username())
        .ifPresent(problem -> {
          throw new IllegalStateException("SUPER_ADMIN_PASSWORD can't be used. " + problem);
        });
    var hash = passwords.hashNew(settings.password(), settings.username(), "password");
    var user = users.addSuperAdmin(farmId, settings.username(), settings.email(), hash);
    audit.info("User {} created as the first Super Admin", user.id());
  }
}
