package com.nyxos.identity.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "role_assignment", schema = "identity")
public class RoleAssignment {
  @Id
  private UUID id;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Column(nullable = false)
  private String role;

  @Column(name = "granted_at", nullable = false)
  private Instant grantedAt;

  @Column(name = "granted_by", nullable = false)
  private String grantedBy;

  protected RoleAssignment() {}

  public RoleAssignment(UUID userId, String role, String grantedBy) {
    this.id = UUID.randomUUID();
    this.userId = userId;
    this.role = role;
    this.grantedAt = Instant.now();
    this.grantedBy = grantedBy;
  }

  public UUID getId() { return id; }
  public UUID getUserId() { return userId; }
  public String getRole() { return role; }
}