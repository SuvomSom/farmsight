package com.farmsight.identity.profile;

import static org.assertj.core.api.Assertions.assertThat;

import com.farmsight.identity.support.ApiTest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import org.springframework.util.LinkedMultiValueMap;

class ProfileIT extends ApiTest {

  private static final byte[] PNG = image(0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n');
  private static final byte[] JPEG = image(0xFF, 0xD8, 0xFF, 0xE0);

  @Value("${farmsight.photos.directory}")
  private Path photos;

  private UUID id;
  private String token;

  @BeforeEach
  void signIn() throws IOException {
    id = createUser("rahim", "STAFF", "ACTIVE");
    token = signIn("rahim");
    for (var file : savedPhotos()) {
      Files.delete(file);
    }
  }

  @Test
  void showsTheirOwnProfile() {
    get(token, "/users/me")
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.id")
        .isEqualTo(id.toString())
        .jsonPath("$.email")
        .isEqualTo("rahim@example.com")
        .jsonPath("$.hasPhoto")
        .isEqualTo(false)
        .jsonPath("$.passwordHash")
        .doesNotExist();
  }

  @Test
  void changesNameAndPhoneWithoutThePassword() {
    put(token, "/users/me", profile("rahim@example.com", null))
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.fullName")
        .isEqualTo("New Name")
        .jsonPath("$.phone")
        .isEqualTo("01800000000");
  }

  @Test
  void aNewEmailNeedsThePasswordBecauseResetCodesGoThere() {
    put(token, "/users/me", profile("new@example.com", null)).expectStatus().isForbidden();
    put(token, "/users/me", profile("new@example.com", "not the password"))
        .expectStatus()
        .isForbidden()
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("PASSWORD_NEEDED");
    assertThat(column(id, "email")).isEqualTo("rahim@example.com");

    put(token, "/users/me", profile("New@example.com", PASSWORD)).expectStatus().isOk();
    assertThat(column(id, "email")).isEqualTo("new@example.com");
  }

  @Test
  void anEmailOfSomeoneElseIsRefused() {
    createUser("karim", "STAFF", "ACTIVE");

    put(token, "/users/me", profile("karim@example.com", PASSWORD))
        .expectStatus()
        .isEqualTo(409)
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("EMAIL_TAKEN");
  }

  @Test
  void nobodyCanGiveThemselvesARole() {
    var form = profile("rahim@example.com", null);
    form.put("role", "SUPER_ADMIN");
    form.put("status", "ACTIVE");

    put(token, "/users/me", form);

    assertThat(column(id, "role")).isEqualTo("STAFF");
  }

  @Test
  void savesAPhotoAndShowsItAgain() throws IOException {
    get(token, "/users/me/photo").expectStatus().isNotFound();

    upload(PNG).expectStatus().isNoContent();

    var answer =
        get(token, "/users/me/photo")
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentType(MediaType.IMAGE_PNG)
            .expectHeader()
            .valueEquals("X-Content-Type-Options", "nosniff")
            .expectBody(byte[].class)
            .returnResult();
    assertThat(answer.getResponseBody()).isEqualTo(PNG);
    get(token, "/users/me").expectBody().jsonPath("$.hasPhoto").isEqualTo(true);
    assertThat(savedPhotos()).hasSize(1);
  }

  @Test
  void aNewPhotoReplacesTheOldFile() throws IOException {
    upload(PNG).expectStatus().isNoContent();
    upload(JPEG).expectStatus().isNoContent();

    get(token, "/users/me/photo").expectHeader().contentType(MediaType.IMAGE_JPEG);
    assertThat(savedPhotos()).hasSize(1);
  }

  @Test
  void looksAtTheContentAndNotAtTheFileName() throws IOException {
    upload("<script>alert(1)</script>".getBytes())
        .expectStatus()
        .isBadRequest()
        .expectBody()
        .jsonPath("$.code")
        .isEqualTo("NOT_AN_IMAGE");

    assertThat(savedPhotos()).isEmpty();
  }

  @Test
  void refusesAPhotoOverTwoMegabytes() throws IOException {
    upload(Arrays.copyOf(PNG, 2 * 1024 * 1024 + 1)).expectStatus().isEqualTo(413);

    assertThat(savedPhotos()).isEmpty();
  }

  private ResponseSpec upload(byte[] content) {
    var headers = new HttpHeaders();
    headers.setContentType(MediaType.IMAGE_PNG);
    var file =
        new ByteArrayResource(content) {
          @Override
          public String getFilename() {
            return "../../photo.png";
          }
        };
    var form = new LinkedMultiValueMap<String, Object>();
    form.add("photo", new org.springframework.http.HttpEntity<>(file, headers));
    return put(token, "/users/me/photo", form);
  }

  private Path[] savedPhotos() throws IOException {
    if (!Files.exists(photos)) {
      return new Path[0];
    }
    try (var files = Files.list(photos)) {
      return files.toArray(Path[]::new);
    }
  }

  private static Map<String, String> profile(String email, String password) {
    var form = new HashMap<String, String>();
    form.put("fullName", "New Name");
    form.put("phone", "01800000000");
    form.put("email", email);
    form.put("currentPassword", password);
    return form;
  }

  private static byte[] image(int... firstBytes) {
    var content = new byte[1000];
    for (int i = 0; i < firstBytes.length; i++) {
      content[i] = (byte) firstBytes[i];
    }
    return content;
  }
}
