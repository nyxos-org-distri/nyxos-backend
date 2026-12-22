package com.nyxos.identity.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_profile", schema = "identity")
public class UserProfile {
  @Id
  private UUID id;

  @Column(name = "directory_dn", nullable = false)
  private String directoryDn;

  @Column(nullable = false, unique = true)
  private String email;

  @Column(name = "display_name", nullable = false)
  private String displayName;

  @Column(name = "first_name")
  private String firstName;

  @Column(name = "last_name")
  private String lastName;

  @Column(name = "phone_number")
  private String phoneNumber;

  @Column(name = "email_verified", nullable = false)
  private boolean emailVerified;

  @Column(name = "phone_verified", nullable = false)
  private boolean phoneVerified;

  @Column(nullable = false)
  private String status;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected UserProfile() {}

  public UserProfile(UUID id, String directoryDn, String email, String displayName) {
    this(id, directoryDn, email, displayName, null, null, null, false);
  }

  public UserProfile(
      UUID id,
      String directoryDn,
      String email,
      String displayName,
      String firstName,
      String lastName,
      String phoneNumber,
      boolean emailVerified) {
    this.id = id;
    this.directoryDn = directoryDn;
    this.email = email.toLowerCase();
    this.displayName = displayName;
    this.firstName = firstName;
    this.lastName = lastName;
    this.phoneNumber = phoneNumber;
    this.emailVerified = emailVerified;
    this.phoneVerified = false;
    this.status = "ACTIVE";
    this.createdAt = Instant.now();
    this.updatedAt = this.createdAt;
  }

  public UUID getId() { return id; }
  public String getDirectoryDn() { return directoryDn; }
  public String getEmail() { return email; }
  public String getDisplayName() { return displayName; }
  public String getFirstName() { return firstName; }
  public String getLastName() { return lastName; }
  public String getPhoneNumber() { return phoneNumber; }
  public boolean isEmailVerified() { return emailVerified; }
  public boolean isPhoneVerified() { return phoneVerified; }
  public String getStatus() { return status; }
  public Instant getCreatedAt() { return createdAt; }
  public Instant getUpdatedAt() { return updatedAt; }

  public void updateContactName(String firstName, String lastName) {
    this.firstName = firstName;
    this.lastName = lastName;
    this.displayName = (firstName + " " + lastName).trim();
    this.updatedAt = Instant.now();
  }

  public void updateEmail(String newEmail, boolean verified) {
    this.email = newEmail.toLowerCase();
    this.emailVerified = verified;
    this.updatedAt = Instant.now();
  }

  public void updatePhoneNumber(String newPhoneNumber, boolean verified) {
    this.phoneNumber = newPhoneNumber;
    this.phoneVerified = verified;
    this.updatedAt = Instant.now();
  }
}