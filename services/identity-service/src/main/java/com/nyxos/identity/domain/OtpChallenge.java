package com.nyxos.identity.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "otp_challenge", schema = "identity")
public class OtpChallenge {
  @Id
  private UUID id;

  @Column(nullable = false)
  private String target;

  @Column(nullable = false)
  private String channel;

  @Column(nullable = false)
  private String purpose;

  @Column(name = "code_hash", nullable = false)
  private String codeHash;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "consumed_at")
  private Instant consumedAt;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected OtpChallenge() {}

  public OtpChallenge(
      UUID id,
      String target,
      String channel,
      String purpose,
      String codeHash,
      Instant expiresAt) {
    this.id = id;
    this.target = target.toLowerCase();
    this.channel = channel.toUpperCase();
    this.purpose = purpose.toUpperCase();
    this.codeHash = codeHash;
    this.expiresAt = expiresAt;
    this.createdAt = Instant.now();
  }

  public UUID getId() { return id; }
  public String getTarget() { return target; }
  public String getChannel() { return channel; }
  public String getPurpose() { return purpose; }
  public String getCodeHash() { return codeHash; }
  public Instant getExpiresAt() { return expiresAt; }
  public Instant getConsumedAt() { return consumedAt; }

  public boolean isUsable(Instant now) {
    return consumedAt == null && now.isBefore(expiresAt);
  }

  public void markConsumed() {
    this.consumedAt = Instant.now();
  }
}