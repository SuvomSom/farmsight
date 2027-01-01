package com.farmsight.identity.profile;

import com.farmsight.identity.auth.SignedInUser;
import com.farmsight.identity.error.ApiException;
import com.farmsight.identity.user.UserView;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Everyone's own profile. There is no user ID in the address, so nobody can ask for another. */
@RestController
@RequestMapping("/users/me")
class ProfileController {

  private final ProfileService service;
  private final PhotoStore photos;

  ProfileController(ProfileService service, PhotoStore photos) {
    this.service = service;
    this.photos = photos;
  }

  @GetMapping
  UserView show(@AuthenticationPrincipal SignedInUser current) {
    return UserView.of(current.user());
  }

  @PutMapping
  UserView update(
      @AuthenticationPrincipal SignedInUser current, @Valid @RequestBody ProfileForm form) {
    return UserView.of(service.update(current.user(), form));
  }

  @PutMapping("/photo")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void replacePhoto(@AuthenticationPrincipal SignedInUser current, @RequestPart MultipartFile photo)
      throws IOException {
    service.replacePhoto(current.user(), photo.getBytes());
  }

  @GetMapping("/photo")
  ResponseEntity<Resource> photo(@AuthenticationPrincipal SignedInUser current) {
    var name = current.user().photoPath();
    if (name == null) {
      throw new ApiException(HttpStatus.NOT_FOUND, "NO_PHOTO", "There is no photo yet.");
    }
    return ResponseEntity.ok()
        .contentType(PhotoType.ofFileName(name).mediaType())
        .body(new FileSystemResource(photos.find(name)));
  }
}
