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

  @Column(nullable = false)
  private String status;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected UserProfile() {}

  public UserProfile(UUID id, String directoryDn, String email, String displayName) {
    this.id = id;
    this.directoryDn = directoryDn;
    this.email = email.toLowerCase();
    this.displayName = displayName;
    this.status = "ACTIVE";
    this.createdAt = Instant.now();
    this.updatedAt = this.createdAt;
  }

  public UUID getId() { return id; }
  public String getDirectoryDn() { return directoryDn; }
  public String getEmail() { return email; }
  public String getDisplayName() { return displayName; }
  public String getStatus() { return status; }
  public Instant getCreatedAt() { return createdAt; }
}