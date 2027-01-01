package com.farmsight.identity.auth;

import com.farmsight.identity.error.ApiException;
import com.farmsight.identity.farm.Farms;
import com.farmsight.identity.user.Passwords;
import com.farmsight.identity.user.Role;
import com.farmsight.identity.user.User;
import com.farmsight.identity.user.Users;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class SignUpService {

  private static final Logger log = LoggerFactory.getLogger(SignUpService.class);

  private final Users users;
  private final Farms farms;
  private final Passwords passwords;

  SignUpService(Users users, Farms farms, Passwords passwords) {
    this.users = users;
    this.farms = farms;
    this.passwords = passwords;
  }

  User signUp(SignUpForm form) {
    if (form.requestedRole() == Role.SUPER_ADMIN) {
      throw ApiException.invalidField("requestedRole", "Nobody can apply for this role.");
    }
    var hash = passwords.hashNew(form.password(), form.username(), "password");
    var user =
        users.addPending(
            farms.farmForNewUsers(),
            form.username(),
            form.fullName(),
            form.email(),
            form.phone(),
            hash,
            form.requestedRole());
    log.info("User {} signed up and asked for the role {}", user.id(), user.requestedRole());
    return user;
  }
}
