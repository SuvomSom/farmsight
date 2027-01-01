package com.farmsight.identity.profile;

import com.farmsight.identity.error.ApiException;
import com.farmsight.identity.user.Passwords;
import com.farmsight.identity.user.User;
import com.farmsight.identity.user.Users;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
class ProfileService {

  private static final Logger audit = LoggerFactory.getLogger("audit");

  private final Users users;
  private final Passwords passwords;
  private final PhotoStore photos;

  ProfileService(Users users, Passwords passwords, PhotoStore photos) {
    this.users = users;
    this.passwords = passwords;
    this.photos = photos;
  }

  /**
   * A new email needs the password. Reset codes go to that address, so whoever finds an unlocked
   * phone could otherwise take over the account.
   */
  User update(User user, ProfileForm form) {
    boolean newEmail = !Users.normalize(form.email()).equals(user.email());
    if (newEmail && !knowsPassword(user, form.currentPassword())) {
      throw new ApiException(
          HttpStatus.FORBIDDEN, "PASSWORD_NEEDED", "Enter your password to change the email.");
    }
    var updated = users.updateProfile(user.id(), form.fullName(), form.email(), form.phone());
    if (newEmail) {
      audit.info("User {} changed their email", user.id());
    }
    return updated;
  }

  private boolean knowsPassword(User user, String password) {
    return password != null && passwords.matches(password, user.passwordHash());
  }

  void replacePhoto(User user, byte[] content) throws IOException {
    var type =
        PhotoType.ofContent(content)
            .orElseThrow(() ->
                new ApiException(
                    HttpStatus.BAD_REQUEST, "NOT_AN_IMAGE", "Use a JPEG or PNG photo."));
    var name = photos.save(content, type);
    users.replacePhoto(user.id(), name).ifPresent(photos::delete);
  }
}
