package com.farmsight.identity.demo;

import static com.farmsight.identity.user.UserStatus.ACTIVE;
import static com.farmsight.identity.user.UserStatus.BLOCKED;
import static com.farmsight.identity.user.UserStatus.PENDING;

import com.farmsight.identity.user.Role;
import com.farmsight.identity.user.UserStatus;
import java.util.List;
import java.util.UUID;

/**
 * An invented person. The IDs never change, so the sample data of other services can refer to them.
 *
 * @param number makes the ID and the phone number. No phone company in Bangladesh uses 010, and
 *     addresses that end in ".example" never exist, so no real person can be reached
 */
record SampleUser(
    int number, String username, String fullName, Role requestedRole, UserStatus status) {

  static final List<SampleUser> ALL =
      List.of(
          new SampleUser(1, "owner", "Salma Begum", Role.OWNER, ACTIVE),
          new SampleUser(2, "manager", "Karim Hossain", Role.MANAGER, ACTIVE),
          new SampleUser(3, "investor1", "Rahim Uddin", Role.INVESTOR, ACTIVE),
          new SampleUser(4, "investor2", "Farhana Akter", Role.INVESTOR, ACTIVE),
          new SampleUser(5, "investor3", "Jamal Ahmed", Role.INVESTOR, ACTIVE),
          new SampleUser(6, "staff", "Sumon Mia", Role.STAFF, ACTIVE),
          new SampleUser(7, "former-staff", "Habib Molla", Role.STAFF, BLOCKED),
          new SampleUser(8, "applicant1", "Nasrin Sultana", Role.INVESTOR, PENDING),
          new SampleUser(9, "applicant2", "Tareq Mahmud", Role.STAFF, PENDING));

  UUID id() {
    return UUID.fromString("5a3b1e00-0000-4000-8000-%012d".formatted(number));
  }

  String email() {
    return username + "@farmsight.example";
  }

  String phone() {
    return "010%08d".formatted(number);
  }

  boolean isApproved() {
    return status != PENDING;
  }
}
