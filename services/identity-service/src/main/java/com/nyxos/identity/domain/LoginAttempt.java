package com.nyxos.identity.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "login_attempt", schema = "identity")
public class LoginAttempt {
  @Id
  private UUID id;

  @Column(name = "user_id")
  private UUID userId;

  @Column(nullable = false)
  private String username;

  @Column(nullable = false)
  private boolean succeeded;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  @Column(name = "source_ip")
  private String sourceIp;

  protected LoginAttempt() {}

  public LoginAttempt(UUID userId, String username, boolean succeeded, String sourceIp) {
    this.id = UUID.randomUUID();
    this.userId = userId;
    this.username = username.toLowerCase();
    this.succeeded = succeeded;
    this.occurredAt = Instant.now();
    this.sourceIp = sourceIp;
  }
}