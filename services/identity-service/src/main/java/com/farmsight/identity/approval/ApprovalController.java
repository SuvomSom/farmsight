package com.farmsight.identity.approval;

import com.farmsight.identity.auth.SignedInUser;
import com.farmsight.identity.user.Role;
import com.farmsight.identity.user.UserStatus;
import com.farmsight.identity.user.UserView;
import com.farmsight.identity.user.Users;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Only for Super Admins. {@code SecurityConfig} refuses everyone else. */
@RestController
@RequestMapping("/users")
class ApprovalController {

  private final ApprovalService service;
  private final Users users;

  ApprovalController(ApprovalService service, Users users) {
    this.service = service;
    this.users = users;
  }

  @GetMapping
  List<UserView> list(
      @AuthenticationPrincipal SignedInUser admin,
      @RequestParam(required = false) UserStatus status) {
    return users.list(admin.user().farmId(), status).stream().map(UserView::of).toList();
  }

  @PostMapping("/{id}/approve")
  UserView approve(@AuthenticationPrincipal SignedInUser admin, @PathVariable UUID id) {
    return UserView.of(service.approve(admin.user(), id));
  }

  @PostMapping("/{id}/reject")
  UserView reject(@AuthenticationPrincipal SignedInUser admin, @PathVariable UUID id) {
    return UserView.of(service.reject(admin.user(), id));
  }

  @PostMapping("/{id}/block")
  UserView block(@AuthenticationPrincipal SignedInUser admin, @PathVariable UUID id) {
    return UserView.of(service.block(admin.user(), id));
  }

  @PostMapping("/{id}/unblock")
  UserView unblock(@AuthenticationPrincipal SignedInUser admin, @PathVariable UUID id) {
    return UserView.of(service.unblock(admin.user(), id));
  }

  @PutMapping("/{id}/role")
  UserView changeRole(
      @AuthenticationPrincipal SignedInUser admin,
      @PathVariable UUID id,
      @Valid @RequestBody RoleForm form) {
    return UserView.of(service.changeRole(admin.user(), id, form.role()));
  }

  record RoleForm(@NotNull Role role) {}
}
